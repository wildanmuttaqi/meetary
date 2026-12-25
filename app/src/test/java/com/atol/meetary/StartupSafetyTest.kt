package com.atol.meetary

import androidx.compose.ui.graphics.vector.PathParser
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.ui.i18n.EnglishStrings
import com.atol.meetary.ui.i18n.IndonesianStrings
import com.atol.meetary.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.jar.JarFile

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

    @Test
    fun appStrings_instancesLoadWithZeroConstructorArgsForDexSafety() {
        assertEquals(IndonesianStrings, stringsFor(AppLanguage.ID))
        assertEquals(EnglishStrings, stringsFor(AppLanguage.EN))
        assertEquals("Meetary", IndonesianStrings.appName)
        assertEquals("Meetary", EnglishStrings.appName)
        assertTrue(IndonesianStrings::class.java.declaredConstructors.all { it.parameterCount == 0 })
        assertTrue(EnglishStrings::class.java.declaredConstructors.all { it.parameterCount == 0 })
    }

    @Test
    fun allCompiledAppClasses_stayWellUnderDex255ArgumentRegisterLimit() {
        val codeLocation = File(
            requireNotNull(IndonesianStrings::class.java.protectionDomain?.codeSource?.location).toURI()
        )
        val classNames = if (codeLocation.isFile && codeLocation.extension == "jar") {
            JarFile(codeLocation).use { jar ->
                jar.entries().asSequence()
                    .map { it.name }
                    .filter { it.endsWith(".class") }
                    .map { it.removeSuffix(".class").replace('/', '.') }
                    .toList()
            }
        } else {
            codeLocation.walkTopDown()
                .filter { it.isFile && it.extension == "class" }
                .map { it.relativeTo(codeLocation).path.removeSuffix(".class").replace(File.separatorChar, '.') }
                .toList()
        }.filter { it.startsWith("com.atol.meetary.") }

        assertTrue("Expected compiled app classes under $codeLocation", classNames.isNotEmpty())

        val violations = mutableListOf<String>()
        val loader = requireNotNull(IndonesianStrings::class.java.classLoader)
        for (className in classNames) {
            val clazz = runCatching { Class.forName(className, false, loader) }.getOrNull() ?: continue
            clazz.declaredConstructors.forEach { ctor ->
                val slots = ctor.parameterTypes.sumOf {
                    if (it == Long::class.javaPrimitiveType || it == Double::class.javaPrimitiveType) 2 else 1
                } + 1
                if (slots > 200) violations += "${clazz.name}.<init> uses $slots arg registers"
            }
            clazz.declaredMethods.forEach { method ->
                val slots = method.parameterTypes.sumOf {
                    if (it == Long::class.javaPrimitiveType || it == Double::class.javaPrimitiveType) 2 else 1
                } + 1
                if (slots > 200) violations += "${clazz.name}.${method.name} uses $slots arg registers"
            }
        }
        assertTrue("DEX 255-register limit risk: $violations", violations.isEmpty())
    }
}
