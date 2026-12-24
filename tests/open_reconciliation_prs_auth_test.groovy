// Run locally with: groovy tests/open_reconciliation_prs_auth_test.groovy
// Execute the Jenkinsfile with mocked steps; no jobs or shell commands run.

def originalAuthFile = '/credentials/original-quay-auth.json'
def mergedAuthFile = '/workspace/.docker-merged-auth.json'
def environment = [
    WORKSPACE: '/workspace',
    BUILD_USER_EMAIL: 'tester@example.com',
]
def shellCommands = []
def artcdEnvironment = null

def commonlib = [
    artToolsParam: { -> [:] },
    ocpVersionParam: { name, type -> [:] },
    mockParam: { -> [:] },
    checkMock: { -> },
    safeArchiveArtifacts: { patterns -> },
]

def binding = new Binding([
    params: [
        VERSION: '5.2',
        ASSEMBLY: 'stream',
        DATA_PATH: 'https://github.com/openshift-eng/ocp-build-data',
        DATA_GITREF: '',
        ADD_LABELS: '',
        DRY_RUN: false,
    ],
    currentBuild: [number: 1],
    scm: [:],
    env: environment,
    load: { file -> [
        commonlib: commonlib,
        init_artcd_working_dir: { -> },
        cleanWorkspace: { -> },
        withAppCiAsArtPublish: { Closure body -> body() },
    ] },
    node: { Closure body -> body() },
    timestamps: { Closure body -> body() },
    timeout: { options, Closure body -> body() },
    checkout: { scm -> },
    properties: { options -> },
    disableResume: { -> [:] },
    buildDiscarder: { options -> options },
    logRotator: { options -> options },
    string: { options -> options },
    booleanParam: { options -> options },
    file: { options -> options },
    stage: { name, Closure body -> body() },
    wrap: { options, Closure body -> body() },
    withCredentials: { credentials, Closure body ->
        def previousAuthFile = environment.QUAY_AUTH_FILE
        environment.QUAY_AUTH_FILE = originalAuthFile
        try {
            body()
        } finally {
            if (previousAuthFile == null) {
                environment.remove('QUAY_AUTH_FILE')
            } else {
                environment.QUAY_AUTH_FILE = previousAuthFile
            }
        }
    },
    withEnv: { entries, Closure body ->
        def previousEnvironment = new LinkedHashMap(environment)
        entries.each { entry ->
            def parts = entry.split('=', 2)
            environment[parts[0]] = parts.length == 2 ? parts[1] : ''
        }
        try {
            body()
        } finally {
            environment.clear()
            environment.putAll(previousEnvironment)
        }
    },
    sh: { arguments ->
        if (arguments instanceof Map) {
            def command = arguments.script.toString()
            shellCommands.add(command)
            if (command.startsWith('artcd ')) {
                artcdEnvironment = new LinkedHashMap(environment)
            }
            return 0
        }
        shellCommands.add(arguments.toString())
        return 0
    },
    echo: { message -> },
    error: { message -> throw new IllegalStateException(message.toString()) },
    fileExists: { path -> false },
    WORKSPACE: '/workspace',
    BUILD_URL: 'https://jenkins.example.com/job/open-reconciliation-prs/1/',
    JOB_NAME: 'open-reconciliation-prs',
])

new GroovyShell(binding).evaluate(new File('jobs/build/open-reconciliation-prs/Jenkinsfile'))

assert artcdEnvironment != null: 'The artcd command was not executed'
assert artcdEnvironment.REGISTRY_AUTH_FILE == mergedAuthFile: 'REGISTRY_AUTH_FILE must point to the writable merged auth file'
assert artcdEnvironment.QUAY_AUTH_FILE == mergedAuthFile: 'doozer reads QUAY_AUTH_FILE; it must also point to the merged auth file'
assert shellCommands.any { it.contains('oc registry login') && it.contains('--to="${REGISTRY_AUTH_FILE}"') }

println 'PASS: open-reconciliation-prs passes the merged registry auth file to doozer'