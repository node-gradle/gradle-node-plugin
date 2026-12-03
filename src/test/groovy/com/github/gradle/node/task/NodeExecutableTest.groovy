package com.github.gradle.node.task

import com.github.gradle.node.npm.task.NpmSetupTask
import com.github.gradle.node.npm.task.NpxTask
import com.github.gradle.node.util.PlatformHelperKt
import org.gradle.api.GradleException
import spock.lang.IgnoreIf

@IgnoreIf({ System.getProperty("os.name").toLowerCase().contains("windows") })
class NodeExecutableTest extends AbstractTaskTest {
    File binDir
    File fakeNode

    def setup() {
        nodeExtension.resolvedPlatform.set(PlatformHelperKt.parsePlatform("Linux", "x86_64", {}))
        binDir = new File(projectDir, 'fake/bin')
        binDir.mkdirs()
        fakeNode = executable('node')
        executable('npm')
        executable('npx')
    }

    private File executable(String name) {
        def file = new File(binDir, name)
        file.text = '#!/bin/sh\n'
        file.executable = true
        return file
    }

    def "node task runs the explicit executable and puts its directory first on PATH"() {
        given:
        nodeExtension.nodeExecutable.set(fakeNode)
        def task = project.tasks.create('simple', NodeTask)
        mockProjectApiHelperExec(task)
        task.script.set(new File(projectDir, 'script.js'))

        when:
        project.evaluate()
        task.exec()

        then:
        1 * execSpec.setExecutable(fakeNode.absolutePath)
        1 * execSpec.setEnvironment({ it['PATH'].startsWith(binDir.absolutePath + File.pathSeparator) })
    }

    def "npm and npx tasks use npm and npx next to the explicit executable"() {
        given:
        nodeExtension.nodeExecutable.set(fakeNode)
        def task = project.tasks.create('simple', taskType)
        mockProjectApiHelperExec(task)
        configure(task)

        when:
        project.evaluate()
        task.exec()

        then:
        1 * execSpec.setExecutable(new File(binDir, expected).absolutePath)
        1 * execSpec.setEnvironment({ it['PATH'].startsWith(binDir.absolutePath + File.pathSeparator) })

        where:
        taskType | expected | configure
        com.github.gradle.node.npm.task.NpmTask | 'npm' | { it.npmCommand.set(['run', 'x']) }
        NpxTask | 'npx' | { it.command.set('x') }
    }

    def "explicit npmCommand given as absolute path wins over the sibling"() {
        given:
        def other = new File(projectDir, 'other/npm')
        other.parentFile.mkdirs()
        other.text = '#!/bin/sh\n'
        other.executable = true
        nodeExtension.nodeExecutable.set(fakeNode)
        nodeExtension.npmCommand.set(other.absolutePath)
        def task = project.tasks.create('simple', com.github.gradle.node.npm.task.NpmTask)
        mockProjectApiHelperExec(task)
        task.npmCommand.set(['install'])

        when:
        project.evaluate()
        task.exec()

        then:
        1 * execSpec.setExecutable(other.absolutePath)
    }

    def "npmSetup also gets the directory on PATH"() {
        given:
        nodeExtension.nodeExecutable.set(fakeNode)
        nodeExtension.npmVersion.set('9.0.0')
        def task = project.tasks.create('simple', NpmSetupTask)
        mockProjectApiHelperExec(task)

        when:
        project.evaluate()
        task.exec()

        then:
        1 * execSpec.setExecutable(new File(binDir, 'npm').absolutePath)
        1 * execSpec.setEnvironment({ it['PATH'].startsWith(binDir.absolutePath + File.pathSeparator) })
    }

    def "download is ignored when nodeExecutable is set"() {
        given:
        nodeExtension.download.set(true)
        nodeExtension.nodeExecutable.set(fakeNode)

        when:
        project.evaluate()

        then:
        !nodeExtension.download.get()
    }

    def "missing executable fails with a clear message"() {
        given:
        def missing = new File(projectDir, 'nope/node')
        nodeExtension.nodeExecutable.set(missing)
        def task = project.tasks.create('simple', NodeTask)
        task.script.set(new File(projectDir, 'script.js'))

        when:
        project.evaluate()
        task.exec()

        then:
        def e = thrown(GradleException)
        e.message.contains("node.nodeExecutable points to '${missing.absolutePath}'")
        e.message.contains('does not exist')
    }

    def "non-executable file fails with a clear message"() {
        given:
        fakeNode.executable = false
        nodeExtension.nodeExecutable.set(fakeNode)
        def task = project.tasks.create('simple', NodeTask)
        task.script.set(new File(projectDir, 'script.js'))

        when:
        project.evaluate()
        task.exec()

        then:
        def e = thrown(GradleException)
        e.message.contains('is not executable')
    }

    def "behaviour is unchanged when nodeExecutable is unset"() {
        given:
        nodeExtension.download.set(false)
        def task = project.tasks.create('simple', NodeTask)
        mockProjectApiHelperExec(task)
        task.script.set(new File(projectDir, 'script.js'))

        when:
        project.evaluate()
        task.exec()

        then:
        1 * execSpec.setExecutable('node')
        1 * execSpec.setEnvironment({ !(it['PATH'] ?: '').startsWith(binDir.absolutePath) })
    }
}
