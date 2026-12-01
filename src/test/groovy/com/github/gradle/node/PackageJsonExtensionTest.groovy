//file:noinspection GroovyPointlessBoolean
package com.github.gradle.node

import com.github.gradle.AbstractProjectTest
import org.gradle.api.internal.provider.MissingValueException

class PackageJsonExtensionTest extends AbstractProjectTest {
    def 'check standard attributes'() {
        when:
        temporaryFolder.newFile("package.json") << """
            { "name": "test", "version": "1.10.2", "private": false }
        """
        project.apply plugin: 'com.github.node-gradle.node'
        project.evaluate()

        then:
        def ext = project.extensions.getByName(PackageJsonExtension.NAME) as PackageJsonExtension
        ext.name.get() == "test"
        ext.version.get() == "1.10.2"
        ext.private.get() == false
    }

    def 'use a custom nodeProjectDir'() {
        when:
        def subdir = temporaryFolder.newFolder("subdirectory")
        subdir.toPath().resolve("package.json") << """
            { "name": "test", "version": "1.10.2", "private": false }
        """
        project.apply plugin: 'com.github.node-gradle.node'
        project.extensions.getByType(NodeExtension.class).nodeProjectDir.set(project.file("${projectDir}/subdirectory"))
        project.evaluate()

        then:
        def ext = project.extensions.getByName(PackageJsonExtension.NAME) as PackageJsonExtension
        ext.name.get() == "test"
        ext.version.get() == "1.10.2"
        ext.private.get() == false
    }

    def 'get missing attribute'() {
        when:
        temporaryFolder.newFile("package.json") << """
            { "name": "test", "version": "1.10.2", "private": false }
        """
        project.apply plugin: 'com.github.node-gradle.node'
        project.evaluate()
        def ext = project.extensions.getByName(PackageJsonExtension.NAME) as PackageJsonExtension
        ext.homepage.get() == null

        then:
        thrown(MissingValueException)
    }

    def 'get raw attributes'() {
        when:
        temporaryFolder.newFile("package.json") << """
            { "name": "test", "version": "1.10.2", "private": false }
        """
        project.apply plugin: 'com.github.node-gradle.node'
        project.evaluate()

        then:
        def ext = project.extensions.getByName(PackageJsonExtension.NAME) as PackageJsonExtension
        ext.get("name") == "test"
        ext.getBoolean("private") == false
    }

    def 'get nested attributes'() {
        when:
        temporaryFolder.newFile("package.json") << """
            {
            "upper": { "lower": { "end": "done" } }
            }
        """
        project.apply plugin: 'com.github.node-gradle.node'
        project.evaluate()

        then:
        def ext = project.extensions.getByName(PackageJsonExtension.NAME) as PackageJsonExtension
        ext.get("upper", "lower", "end") == "done"
    }
}