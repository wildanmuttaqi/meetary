package com.atol.meetary

import androidx.compose.ui.graphics.vector.PathParser
import androidx.navigation.NavType
import androidx.navigation.navArgument
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupSafetyTest {

    @Test
    fun vectorPaths_parseWithoutCrashInComposePathParser() {
        val paths = listOf(
            "M14,47V18h6.2L32,35.8L43.8,18H50v29h-5.8V28.4L33.8,43.8h-3.6L19.8,28.4V47H14z",
            "M11.5,17h10v2.4h-10zM42.5,17h10v2.4h-10zM11.5,45.6h10.8V48H11.5zM41.7,45.6h10.8V48H41.7z",
            "M50.5,12.5m-4.3,0a4.3,4.3 0,1 1,8.6 0a4.3,4.3 0,1 1,-8.6 0"
        )
        paths.forEach { p ->
            val nodes = PathParser().parsePathString(p).toNodes()
            assertTrue(nodes.isNotEmpty())
        }
    }

    @Test
    fun navArgument_nullableStringWithNullDefault_doesNotThrow() {
        val arg = navArgument("projectId") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
        assertTrue(arg.argument.isNullable)
    }
}
