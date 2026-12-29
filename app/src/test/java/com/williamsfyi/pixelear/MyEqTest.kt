/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import org.robolectric.RuntimeEnvironment
import com.williamsfyi.pixelear.protocol.CustomEq
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MyEqTest {
    @Before fun fresh() {
        val c = RuntimeEnvironment.getApplication()
        c.getSharedPreferences("my_eq", 0).edit().clear().commit()
        MyEq.init(c)
    }

    @Test fun linksMatchWindows() {
        val e = SavedEq("x", "Night drive", CustomEq(4f, -1f, 2.5f))
        assertEquals("pixelear://eq?n=Night%20drive&b=4&m=-1&t=2.5", MyEq.link(e))
        val back = MyEq.parse("Try this ${MyEq.link(e)} !")!!
        assertEquals("Night drive", back.name)
        assertEquals(CustomEq(4f, -1f, 2.5f), back.eq)
        assertNull(MyEq.parse("pixelear://eq?n=x&b=9&m=0&t=0"))
        assertNull(MyEq.parse("pixelear://eq?n=x&b=1&m=0"))
        assertNull(MyEq.parse("https://example.com"))
    }

    @Test fun libraryKeepsNamesUniqueAndSurvivesRestart() {
        val a = MyEq.save("Night drive", CustomEq(4f, -1f, 2f))
        assertThrows(IllegalArgumentException::class.java) { MyEq.save("night DRIVE", CustomEq()) }
        val copy = MyEq.import(SavedEq("", "Night drive", CustomEq(1f, 1f, 1f)))
        assertEquals("Night drive (2)", copy.name)
        MyEq.rename(copy.id, "Podcasts")
        assertEquals(a, MyEq.playing(CustomEq(4f, -1f, 2f)))
        MyEq.init(RuntimeEnvironment.getApplication())
        assertEquals(listOf("Night drive", "Podcasts"), MyEq.list.value.map { it.name })
        MyEq.delete(a.id)
        assertEquals(listOf("Podcasts"), MyEq.list.value.map { it.name })
    }

    @Test fun windowsLibraryFormatReads() {
        val json = """{"version":1,"presets":[{"id":"ab12","name":"Gym","gains":{"bass":5,"mid":0,"treble":-2}}]}"""
        assertEquals(listOf(SavedEq("ab12", "Gym", CustomEq(5f, 0f, -2f))), MyEq.decode(json))
        assertEquals(MyEq.decode(json), MyEq.decode(MyEq.encode(MyEq.decode(json))))
    }
}
