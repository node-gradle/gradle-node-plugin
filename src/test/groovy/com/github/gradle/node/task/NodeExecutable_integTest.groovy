package com.github.gradle.node.task

import com.github.gradle.AbstractIntegTest
import org.gradle.testkit.runner.TaskOutcome
import spock.lang.IgnoreIf

/**
 * Uses fake node/npm/npx shell scripts that only record how they were invoked, so no real Node.js is needed.
 * node, npm and npx are deliberately not on the PATH of the build.
 */
@IgnoreIf({ System.getProperty("os.name").toLowerCase().contains("windows") })
class NodeExecutable_integTest extends AbstractIntegTest {
    File binDir
    File log

    def setup() {
        binDir = directory("fake-node/bin")
        log = new File(projectDir, "invocations.log")
        ["node", "npm", "npx"].each { name ->
            def script = new File(binDir, name)
            // Only shell built-ins: PATH of the build does not contain any other tool
            script.text = """#!/bin/sh
echo "${name} \$* PATH=\$PATH" >> '${log.absolutePath}'
"""
            script.executable = true
        }
        writeFile("script.js", "// not executed by the fake node")
    }

    private void configureBuild(String extra = "") {
        writeBuild("""
            plugins {
                id 'com.github.node-gradle.node'
            }
            node {
                nodeExecutable = file('fake-node/bin/node')
                npmVersion = '9.0.0'
                workDir = file('build/should-stay-empty')
                ${extra}
            }
            task runNode(type: NodeTask) {
                script = file('script.js')
                args = ['a']
            }
            task runNpm(type: NpmTask) {
                npmCommand = ['run', 'x']
            }
            task runNpx(type: NpxTask) {
                command = 'cowsay'
            }
        """)
    }

    private List<String> invocations() {
        return log.exists() ? log.readLines() : []
    }

    def 'node, npm and npx tasks use the explicit executable without node on PATH (#gv.version)'() {
        given:
        gradleVersion = gv
        configureBuild()

        when:
        def result = newRunner("nodeSetup", "npmSetup", "runNode", "runNpm", "runNpx")
                .withEnvironment([PATH: "/nonexistent"])
                .build()

        then:
        result.task(":nodeSetup").outcome == TaskOutcome.SKIPPED
        result.task(":npmSetup").outcome == TaskOutcome.SUCCESS
        result.task(":runNode").outcome == TaskOutcome.SUCCESS
        result.task(":runNpm").outcome == TaskOutcome.SUCCESS
        result.task(":runNpx").outcome == TaskOutcome.SUCCESS
        !fileExists("build/should-stay-empty")

        and:
        def lines = invocations()
        lines.size() == 4
        lines.any { it.startsWith("npm install --global --no-save --prefix") && it.contains("npm@9.0.0") }
        lines.any { it.startsWith("node ") && it.contains("script.js a") }
        lines.any { it.startsWith("npm run x") }
        lines.any { it.startsWith("npx cowsay") }
        // The directory of the executable is first on PATH, including for the setup task
        lines.every { it.contains("PATH=${binDir.absolutePath}:") }

        where:
        gv << GRADLE_VERSIONS_UNDER_TEST
    }

    def 'npmSetup is up-to-date until the executable changes (#gv.version)'() {
        given:
        gradleVersion = gv
        configureBuild()

        when:
        def first = build("npmSetup")
        def second = build("npmSetup")

        then:
        first.task(":npmSetup").outcome == TaskOutcome.SUCCESS
        second.task(":npmSetup").outcome == TaskOutcome.UP_TO_DATE

        when:
        def otherBin = directory("other-node/bin")
        ["node", "npm", "npx"].each { name ->
            def copy = new File(otherBin, name)
            copy.text = new File(binDir, name).text
            copy.executable = true
        }
        buildFile.text = buildFile.text.replace("fake-node/bin/node", "other-node/bin/node")
        def third = build("npmSetup")

        then:
        third.task(":npmSetup").outcome == TaskOutcome.SUCCESS

        where:
        gv << GRADLE_VERSIONS_UNDER_TEST
    }

    def 'a missing executable fails with a clear message (#gv.version)'() {
        given:
        gradleVersion = gv
        configureBuild()
        buildFile.text = buildFile.text.replace("fake-node/bin/node", "fake-node/bin/missing")

        when:
        def result = newRunner("runNode").buildAndFail()

        then:
        result.output.contains("node.nodeExecutable points to '${new File(binDir, 'missing').absolutePath}', which does not exist")
        invocations().isEmpty()

        where:
        gv << GRADLE_VERSIONS_UNDER_TEST
    }

    def 'a non-executable file fails with a clear message (#gv.version)'() {
        given:
        gradleVersion = gv
        configureBuild()
        new File(binDir, "node").executable = false

        when:
        def result = newRunner("runNode").buildAndFail()

        then:
        result.output.contains("which is not executable")

        where:
        gv << GRADLE_VERSIONS_UNDER_TEST
    }
}
