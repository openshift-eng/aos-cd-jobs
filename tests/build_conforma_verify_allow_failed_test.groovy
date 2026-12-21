// Run locally with: groovy tests/build_conforma_verify_allow_failed_test.groovy
// Execute the Jenkinsfile with mocked steps; no jobs or shell commands run.
for (Boolean allowFailed : [null, false, true]) {
    def commands = []
    def definitions = []
    def commonlib = [
        describeJob: { name, description -> },
        dryrunParam: { -> [:] },
        mockParam: { -> [:] },
        artToolsParam: { -> [:] },
        checkMock: { -> },
        cleanCommaList: { value -> value },
        safeArchiveArtifacts: { patterns -> },
    ]
    def parameters = [GROUP: 'openshift-5.1', ASSEMBLY: 'test', BUILD_LIST: 'image-v5.1.0-1']
    if (allowFailed != null) parameters.ALLOW_FAILED = allowFailed
    def binding = new Binding([
        params: parameters,
        currentBuild: [number: 1], scm: [:],
        load: { file -> [commonlib: commonlib,
            withAppCiAsArtPublish: { Closure body -> body() },
            init_artcd_working_dir: { -> }, cleanWorkspace: { -> }] },
        node: { Closure body -> body() },
        timestamps: { Closure body -> body() },
        checkout: { scm -> },
        properties: { options -> definitions.addAll(options) },
        disableResume: { -> [:] },
        buildDiscarder: { options -> options },
        logRotator: { options -> options },
        string: { options -> options },
        booleanParam: { options -> options },
        file: { options -> options },
        sshagent: { credentials, Closure body -> body() },
        stage: { name, Closure body -> body() },
        sh: { Map options -> commands.add(options.script.toString()) },
        withCredentials: { credentials, Closure body -> body() },
        withEnv: { environment, Closure body -> body() },
        BUILD_URL: 'https://jenkins.example.com/job/build-conforma-verify/1/',
        JOB_NAME: 'build-conforma-verify',
    ])
    new GroovyShell(binding).evaluate(new File('jobs/build/build-conforma-verify/Jenkinsfile'))

    def allowFailedParam = definitions.find { it.parameterDefinitions }.parameterDefinitions.find {
        it.name == 'ALLOW_FAILED'
    }
    assert allowFailedParam != null
    assert allowFailedParam.defaultValue == false
    assert commands.size() == 1
    assert commands.first().contains('--allow-failed') == (allowFailed == true)
    assert commands.first().contains('--builds=image-v5.1.0-1')
}
println 'PASS: conforma failed-NVR opt-in (unset, false, true)'
