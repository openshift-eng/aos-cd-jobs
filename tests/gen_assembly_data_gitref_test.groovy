// Run locally with: groovy tests/gen_assembly_data_gitref_test.groovy
// Execute the Jenkinsfile with mocked steps; no jobs or shell commands run.
def defaultPath = 'https://github.com/openshift-eng/ocp-build-data'
for (boolean dryRun : [false, true]) {
    for (String path : [defaultPath, "${defaultPath}.git/", '', 'https://github.com/locriandev/ocp-build-data']) {
        for (String ref : ['', 'feature/rhcos-from-konflux-5.1', 'test-tag', 'abc123']) {
            def commands = []
            def shellSteps = []
            def definitions = []
            def commonlib = [
                describeJob: { name, description -> },
                artToolsParam: { -> [:] },
                ocpVersionParam: { name, type -> [:] },
                mockParam: { -> [:] },
                checkMock: { -> },
                shell: { Map arguments -> commands.add(arguments.script.toString()) },
                safeArchiveArtifacts: { patterns -> },
            ]
            def binding = new Binding([
                params: [BUILD_VERSION: '5.1', ASSEMBLY_NAME: 'art-test',
                    DOOZER_DATA_PATH: path, DOOZER_DATA_GITREF: ref, DRY_RUN: dryRun],
                currentBuild: [displayName: '#1'], scm: [:],
                load: { file -> [commonlib: commonlib, cleanWorkdir: { directory -> },
                    withAppCiAsArtPublish: { Closure body -> body() }] },
                node: { Closure body -> body() },
                timestamps: { Closure body -> body() },
                wrap: { options, Closure body -> body() },
                checkout: { scm -> },
                properties: { options -> definitions.addAll(options) },
                disableResume: { -> [:] },
                buildDiscarder: { options -> options },
                logRotator: { options -> options },
                string: { options -> options },
                booleanParam: { options -> options },
                file: { options -> options },
                stage: { name, Closure body -> body() },
                error: { message -> throw new IllegalStateException(message.toString()) },
                sh: { command -> shellSteps.add(command.toString()) },
                withCredentials: { credentials, Closure body -> body() },
                withEnv: { environment, Closure body -> body() },
                BUILD_URL: 'https://jenkins.example.com/job/gen-assembly/1/',
            ])
            def pipeline = new GroovyShell(binding).parse(new File('jobs/build/gen-assembly/Jenkinsfile'))
            boolean allowed = dryRun || (!ref && path in [defaultPath, defaultPath + '.git/', ''])
            try {
                pipeline.run()
                assert allowed: "Live build unexpectedly accepted path=${path}, ref=${ref}"
            } catch (IllegalStateException expected) {
                assert !allowed
                assert expected.message == 'Custom DOOZER_DATA_PATH or DOOZER_DATA_GITREF requires DRY_RUN=true.'
            }
            assert definitions.find { it.parameterDefinitions }.parameterDefinitions.any {
                it.name == 'DOOZER_DATA_GITREF' && it.defaultValue == ''
            }
            if (allowed) {
                assert commands.size() == 1
                assert commands.first().contains('--dry-run') == dryRun
                assert commands.first().contains('--data-gitref=') == (ref != '')
                if (ref) assert commands.first().contains("--data-gitref=${ref}")
                assert commands.first().contains("--data-path ${path ?: defaultPath}")
                assert commands.first().contains('-g openshift-5.1')
            } else {
                assert !commands
                assert !shellSteps
            }
        }
    }
}
println 'PASS: gen-assembly data refs and live-build guards (32 combinations)'
