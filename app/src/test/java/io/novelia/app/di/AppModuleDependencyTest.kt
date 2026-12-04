package io.novelia.app.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.annotation.KoinInternalApi

@OptIn(KoinInternalApi::class)
class AppModuleDependencyTest {

    @Test
    fun `automatic constructor dependencies have unqualified bindings`() {
        // Read registrations so new singleOf/viewModelOf entries join this check automatically.
        // Inspect metadata only: creating every ViewModel would trigger database/network work.
        val source = File("src/main/java/io/novelia/app/di/appModule.kt").readText()
        val constructorNames = Regex("(?:singleOf|viewModelOf)\\s*\\(\\s*::(\\w+)")
            .findAll(source.lineSequence().filterNot { it.trimStart().startsWith("//") }.joinToString("\n"))
            .map { it.groupValues[1] }.toSet()
        assertTrue("No automatic constructor registrations found", constructorNames.isNotEmpty())

        val definitions = (appModule.mappings.values + appDatabaseModule.mappings.values)
            .map { it.beanDefinition }.distinct()
        val registeredTypes = definitions.filter { it.qualifier == null }
            .flatMap { listOf(it.primaryType.java) + it.secondaryTypes.map { type -> type.java } }
            .toSet()
        // Supplied by androidContext and Koin's Android ViewModel factory.
        val frameworkTypes = setOf(Context::class.java, Application::class.java, SavedStateHandle::class.java)
        val missing = mutableListOf<String>()
        for (name in constructorNames) {
            val definition = definitions.single { it.primaryType.simpleName == name }
            val constructor = definition.primaryType.java.declaredConstructors
                .filterNot { it.isSynthetic }.maxBy { it.parameterCount }
            for (parameter in constructor.parameterTypes) {
                if (parameter !in registeredTypes && parameter !in frameworkTypes) {
                    missing += "$name -> ${parameter.name}"
                }
            }
        }
        assertTrue("Unregistered constructor dependencies:\n${missing.joinToString("\n")}", missing.isEmpty())
    }
}
