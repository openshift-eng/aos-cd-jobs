#!/usr/bin/env groovy

node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib
    commonlib.describeJob("golang-builder", """
        <h2>Build and update golang-builder images</h2>
        <b>Timing</b>: This is only ever run by humans, as needed. No job should be calling it.

        BUILD_VERSION is optional. Leave it empty and targets come from group.yml of every openshift-X.Y
        branch in pre-release, signing or release phase, resolved per RHEL version:
        <ul>
          <li>TAG_BUILD tags each golang RPM only into the override tags of versions that support its RHEL
              version and whose GO_RPM_BUILDROOT (or GO_LATEST) matches the golang major.minor.</li>
          <li>A RHEL version with no such OCP version is never tagged. Its builder is built from a go-scoped
              golang-&lt;go&gt;-elN plashet on an OCP version that supports that RHEL version.</li>
          <li>Golang tracker bugs are updated for every version that uses the golang major.minor.</li>
          <li>To move GO_LATEST or GO_RPM_BUILDROOT, open an ocp-build-data PR first, then rerun with TAG_BUILD.</li>
        </ul>
        Set BUILD_VERSION to target exactly one OCP version, e.g. extended-support 4.12-4.18. TAG_BUILD then
        tags only into that version, and only when its GO_RPM_BUILDROOT (or GO_LATEST) matches.
    """)

    // Expose properties for a parameterized build
    properties(
        [
            disableResume(),
            buildDiscarder(logRotator(daysToKeepStr: '30')),
            [
                $class: 'ParametersDefinitionProperty',
                parameterDefinitions: [
                    commonlib.ocpVersionParam('BUILD_VERSION', '4plus', ['']) + [
                        description: '(Optional) Target exactly this OCP version, e.g. extended-support 4.12-4.18. Empty: every openshift-X.Y branch in pre-release, signing or release phase.',
                    ],
                    string(
                        name: 'DOOZER_DATA_PATH',
                        description: 'ocp-build-data fork to use (e.g. test customizations on your own fork)',
                        defaultValue: "https://github.com/openshift-eng/ocp-build-data",
                        trim: true,
                    ),
                    string(
                        name: 'DOOZER_DATA_GITREF',
                        description: '(Optional) Doozer data path git [branch / tag / sha] to use',
                        defaultValue: "",
                        trim: true,
                    ),
                    string(
                        name: 'GOLANG_NVRS',
                        description: 'Golang NVRs (one or multiple but atmost one for a rhel version) that you expect to build images for. This is to ensure that the right compiler nvrs are picked up (comma/space separated)',
                        defaultValue: "",
                        trim: true,
                    ),
                    string(
                        name: 'FIXED_CVES',
                        description: 'CVEs that are confirmed to be fixed in all given golang nvrs (comma separated). This will be used to fetch relevant Tracker bugs and move them to ON_QA state if determined to be fixed (nightly is found containing fixed builds)',
                    ),
                    booleanParam(
                        name: 'FORCE_UPDATE_TRACKERS',
                        description: 'Force update found tracker bugs for the given CVEs, even if the latest nightly is not found containing fixed builds',
                    ),
                    booleanParam(
                        name: 'TAG_BUILD',
                        description: 'Tag each golang RPM into the override tag of every active OCP version that supports its RHEL version and whose group.yml GO_RPM_BUILDROOT (or GO_LATEST) matches the golang major.minor. With BUILD_VERSION set, only that version. Other versions are never tagged.',
                    ),
                    string(
                        name: 'ART_JIRA',
                        description: 'ART jira ticket number to be used for reference when creating tickets/PRs',
                        defaultValue: "",
                        trim: true,
                    ),
                    booleanParam(
                        name: 'FORCE_IMAGE_BUILD',
                        description: 'Do not check if there is already a golang builder image with the rpm, but build a new one anyway',
                    ),
                    choice(
                        name: 'BUILD_SYSTEM',
                        choices: ['konflux'],
                        description: 'Build system for golang-builder images. Only konflux is supported.',
                    ),
                    choice(
                        name: 'ASSEMBLY',
                        choices: ['stream', 'test'],
                        description: 'Stream-type assembly to use for golang-builder operations. Defaults to stream.',
                    ),
                    booleanParam(
                        name: 'EXTERNAL_GOLANG_RPMS',
                        description: 'Use golang RPMs from external repos (not tagged in rhaos build tags). Skips tagging and availability checks.',
                        defaultValue: false,
                    ),
                    choice(
                        name: 'NETWORK_MODE',
                        description: 'Override network mode for Konflux builds',
                        choices: [
                            "",
                            "hermetic",
                            "internal-only",
                            "open"
                        ].join("\n")
                    ),
                    commonlib.mockParam(),
                    commonlib.dryrunParam(),
                    commonlib.artToolsParam(),
                ]
            ],
        ]
    )

    commonlib.checkMock()

    stage('Validate Parameters') {
        if (!params.GOLANG_NVRS) {
            error("You must provide golang NVR(s) that you expect to build images for. This is to ensure that the right compiler nvrs are picked up")
        }

        if (!params.ART_JIRA) {
            error("You must provide an ART jira ticket id for reference.")
        }
    }

    try {
        stage('Build golang-builder images') {
            def golang_nvrs = commonlib.cleanSpaceList(params.GOLANG_NVRS)
            withCredentials([
                string(credentialsId: 'art-bot-jenkins-gitlab', variable: 'GITLAB_TOKEN'),
                string(credentialsId: 'jenkins-service-account', variable: 'JENKINS_SERVICE_ACCOUNT'),
                string(credentialsId: 'jenkins-service-account-token', variable: 'JENKINS_SERVICE_ACCOUNT_TOKEN'),
                string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                string(credentialsId: 'redis-server-password', variable: 'REDIS_SERVER_PASSWORD'),
                string(credentialsId: 'openshift-bot-token', variable: 'GITHUB_TOKEN'),
                file(credentialsId: 'konflux-gcp-app-creds-prod', variable: 'GOOGLE_APPLICATION_CREDENTIALS'),
                string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
                file(credentialsId: 'konflux-bot-0-ocp-art-tenant-sa', variable: 'KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                file(credentialsId: 'creds_registry.redhat.io', variable: 'KONFLUX_OPERATOR_INDEX_AUTH_FILE'),
            ]) {
                withEnv(["BUILD_URL=${BUILD_URL}", "JOB_NAME=${JOB_NAME}", 'DOOZER_DB_NAME=art_dash']) {
                    script {
                        // Prepare working dir
                        buildlib.init_artcd_working_dir()

                        // Create artcd command
                        def cmd = [
                            "artcd",
                            "-v",
                            "--working-dir=./artcd_working",
                            "--config=./config/artcd.toml",
                        ]
                        if (params.DRY_RUN) {
                            cmd << "--dry-run"
                        }
                        cmd += [
                            "update-golang",
                            "--art-jira=${params.ART_JIRA}",
                            "${golang_nvrs}"
                        ]
                        if (params.BUILD_VERSION) {
                            cmd << "--ocp-version=${params.BUILD_VERSION}"
                        }
                        if (params.DOOZER_DATA_PATH) {
                            cmd << "--data-path=${params.DOOZER_DATA_PATH}"
                        }
                        if (params.DOOZER_DATA_GITREF) {
                            cmd << "--data-gitref=${params.DOOZER_DATA_GITREF}"
                        }
                        if (params.FIXED_CVES) {
                            cmd << "--cves=${params.FIXED_CVES}"
                        }
                        if (params.FORCE_UPDATE_TRACKERS) {
                            cmd << "--force-update-tracker"
                        }
                        if (params.TAG_BUILD) {
                            cmd << "--tag-builds"
                        }
                        if (!params.DRY_RUN) {
                            cmd << "--confirm"
                        }
                        if (params.FORCE_IMAGE_BUILD) {
                            cmd << "--force-image-build"
                        }
                        if (params.BUILD_SYSTEM) {
                            cmd << "--build-system=${params.BUILD_SYSTEM}"
                        }
                        cmd << "--assembly=${params.ASSEMBLY}"
                        if (params.EXTERNAL_GOLANG_RPMS) {
                            cmd << "--external-golang-rpms"
                        }
                        if (params.NETWORK_MODE && params.NETWORK_MODE != "") {
                            cmd << "--network-mode=${params.NETWORK_MODE}"
                        }

                        // Run pipeline
                        timeout(activity: true, time: 60, unit: 'MINUTES') { // if there is no log activity for 1 hour
                            echo "Will run ${cmd.join(' ')}"
                            sh(script: cmd.join(' '), returnStdout: true)
                        } // timeout

                        commonlib.safeArchiveArtifacts([
                            "artcd_working/**/*.json",
                            "artcd_working/**/*.log",
                            "artcd_working/**/*.yaml",
                            "artcd_working/**/*.yml",
                        ])
                    }
                }
            }
        }
    } finally {
        stage('Clean up') {
            buildlib.cleanWorkspace()
        }
    }
    }
}
