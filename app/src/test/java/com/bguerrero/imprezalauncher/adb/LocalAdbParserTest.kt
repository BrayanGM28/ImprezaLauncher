package com.bguerrero.imprezalauncher.adb

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalAdbParserTest {

    @Test
    fun regexAndTaskParserMatchAndroid10Dumpsys() {
        val sample = """
            * Task{1234abcd #410 type=standard A=com.google.android.apps.maps U=0 StackId=12 sz=1}
            * Task{5678ef01 #415 type=standard A=com.google.android.apps.youtube.music U=0 StackId=15 sz=1}
        """.trimIndent()
        val matches = LocalAdbClient.taskBlockRegex.findAll(sample).toList()
        assertEquals(2, matches.size)
        assertEquals("410", matches[0].groupValues[1])
        assertEquals(
            "com.google.android.apps.maps",
            LocalAdbClient.packageRegex.find(matches[0].value)?.groupValues?.get(1),
        )
    }
}
