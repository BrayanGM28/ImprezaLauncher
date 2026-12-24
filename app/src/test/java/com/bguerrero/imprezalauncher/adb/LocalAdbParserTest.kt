package com.bguerrero.imprezalauncher.adb

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalAdbParserTest {

    @Test
    fun regexAndTaskParserMatchAndroid10Dumpsys() {
        val sample = """
            Stack id=12 bounds=[184,134][1350,847] displayId=0 userId=0
              taskId=410: com.google.android.apps.maps/com.google.android.maps.MapsActivity bounds=[184,134][1350,847]
            * TaskRecord{5678ef01 #415 A=com.google.android.apps.youtube.music U=0 StackId=15 sz=1}
            * Task{9999aaaa #420 type=standard A=10123:com.waze U=0 sz=1}
        """.trimIndent()
        val clientTasks = listOf(
            LocalAdbClient.stackTaskRegex.findAll(sample).map {
                it.groupValues[1] to it.groupValues[2]
            }.toList(),
        )
        assertEquals(listOf("410" to "com.google.android.apps.maps"), clientTasks[0])

        val headers = LocalAdbClient.taskHeaderRegex.findAll(sample).toList()
        assertEquals(2, headers.size)
        assertEquals("415", headers[0].groupValues[1])
        assertEquals(
            "com.google.android.apps.youtube.music",
            LocalAdbClient.packageRegex.find(headers[0].value)?.groupValues?.get(1),
        )
        assertEquals("420", headers[1].groupValues[1])
        assertEquals(
            "com.waze",
            LocalAdbClient.packageRegex.find(headers[1].value)?.groupValues?.get(1),
        )
        val stackId = LocalAdbClient.stackIdRegex.find("Stack id=12 windowingMode=5 bounds=[184,134][1350,847]")?.groupValues?.get(1)
        assertEquals("12", stackId)
    }
}
