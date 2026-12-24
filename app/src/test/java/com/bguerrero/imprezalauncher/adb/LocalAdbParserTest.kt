package com.bguerrero.imprezalauncher.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalAdbParserTest {

    @Test
    fun regexAndTaskParserMatchAndroid10Dumpsys() {
        val sample = """
            Stack id=12 bounds=[184,134][1350,847] displayId=0 userId=0
              configuration={1.0 732mcc101mnc [es_CO] ldltr sw600dp w583dp h356dp 320dpi lrg long land finger -keyb/v/h -nav/h winConfig={ mBounds=Rect(184, 134 - 1350, 847) mAppBounds=Rect(184, 134 - 1350, 847) mWindowingMode=freeform mDisplayWindowingMode=fullscreen mActivityType=standard} s.42}
              taskId=410: com.google.android.apps.maps/com.google.android.maps.MapsActivity bounds=[184,134][1350,847]
            * TaskRecord{5678ef01 #415 A=com.google.android.apps.youtube.music U=0 StackId=15 sz=1}
            * Task{9999aaaa #420 type=standard A=10123:com.waze U=0 sz=1}
        """.trimIndent()

        val clientTasks = LocalAdbClient.stackTaskRegex.findAll(sample).map {
            it.groupValues[1] to it.groupValues[2]
        }.toList()
        assertEquals(listOf("410" to "com.google.android.apps.maps"), clientTasks)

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
        assertEquals(12, LocalAdbClient.stackIdRegex.find(sample)?.groupValues?.get(1)?.toInt())
    }

    @Test
    fun parsesMultilineStacksAndMapsTasksToWindowingMode() {
        val sample = """
            Stack id=349 bounds=[0,0][2000,1200] displayId=0 userId=0
              configuration={1.0 winConfig={ mWindowingMode=fullscreen }}
              taskId=623: com.google.android.apps.youtube.music/.activities.MusicActivity
            Stack id=356 bounds=[1420,160][1940,680] displayId=0 userId=0
              configuration={1.0 winConfig={ mWindowingMode=pinned }}
              taskId=622: com.google.android.apps.maps/com.google.android.maps.MapsActivity
            Stack id=358 bounds=[188,154][1188,1176] displayId=0 userId=0
              configuration={1.0 winConfig={ mWindowingMode=freeform }}
              taskId=625: com.bguerrero.imprezalauncher/.windows.FreeformAnchorActivity

            ACTIVITY MANAGER ACTIVITIES (dumpsys activity activities)
            Display #0 (activities from top to bottom):
              Stack #358: type=standard mode=freeform isSleeping=false bounds=Rect(188, 154 - 1188, 1176)
                * TaskRecord{aaaa1111 #625 A=com.bguerrero.imprezalauncher U=0 StackId=358 sz=1}
              Stack #356: type=standard mode=pinned isSleeping=false bounds=Rect(1420, 160 - 1940, 680)
                * TaskRecord{f11510b #622 A=com.google.android.apps.maps U=0 StackId=356 sz=1}
              Stack #349: type=standard mode=fullscreen isSleeping=false bounds=Rect(0, 0 - 2000, 1200)
                * TaskRecord{b421808 #623 I=com.google.android.apps.youtube.music/.activities.MusicActivity U=0 StackId=349 sz=1}
        """.trimIndent()

        val stacks = LocalAdbClient.parseStacks(sample)
        assertEquals(3, stacks.size)
        assertEquals("fullscreen", stacks.first { it.stackId == 349 }.windowingMode)
        assertEquals("pinned", stacks.first { it.stackId == 356 }.windowingMode)
        assertEquals("freeform", stacks.first { it.stackId == 358 }.windowingMode)
        assertEquals(358, LocalAdbClient.parseFreeformStackId(sample))

        val tasks = LocalAdbClient.parseTasks(sample, stacks)
        val yt = tasks.first { it.taskId == 623 }
        assertEquals("com.google.android.apps.youtube.music", yt.packageName)
        assertEquals(349, yt.stackId)
        assertEquals("fullscreen", yt.windowingMode)

        val maps = tasks.first { it.taskId == 622 }
        assertEquals("com.google.android.apps.maps", maps.packageName)
        assertEquals(356, maps.stackId)
        assertEquals("pinned", maps.windowingMode)

        assertNull(LocalAdbClient.parseFreeformStackId("Stack id=349 bounds=[0,0][2000,1200]\n  configuration={mWindowingMode=fullscreen}"))
    }
}
