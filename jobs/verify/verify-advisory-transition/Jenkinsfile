#!/usr/bin/env groovy

timeout(activity: true, time: 15, unit: 'MINUTES') {
node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib

    commonlib.describeJob("verify-advisory-transition", """
        Verify metadata URLs and move Errata Tool advisories from QE to REL_PREP.
        Excludes MicroShift and transitions QE advisories only. Elliott then
        verifies all active advisories have progressed beyond QE.
        Requires verify-release-success on the shipment MR and adds
        advisory-transition-success after successful processing, removing any fail label.
        Failed attempts add advisory-transition-fail and stop scheduled retries.
        Retry this job manually after fixing the cause, or remove the fail label.
    """)

    properties([
        disableResume(),
        buildDiscarder(logRotator(daysToKeepStr: '30', numToKeepStr: '100')),
        [
            $class: 'ParametersDefinitionProperty',
            parameterDefinitions: [
                commonlib.ocpVersionParam('BUILD_VERSION', '4plus'),
                commonlib.artToolsParam(),
                booleanParam(
                    name: 'REPORT_TO_SLACK',
                    description: 'Post the final result to the release Slack channel',
                    defaultValue: false,
                ),
                booleanParam(
                    name: 'REPORT_TO_MR',
                    description: 'Post this run link to the shipment merge request',
                    defaultValue: false,
                ),
                commonlib.dryrunParam(),
                commonlib.mockParam(),
                string(
                    name: 'ASSEMBLY',
                    description: 'Assembly whose advisories should move to REL_PREP (e.g. 4.22.9)',
                    defaultValue: "",
                    trim: true,
                ),
            ]
        ],
    ])
    commonlib.checkMock()
    if (!params.ASSEMBLY) {
        error("ASSEMBLY is required")
    }

    try {
        lock(resource: "verify-advisory-transition-${params.BUILD_VERSION}-${params.ASSEMBLY}", skipIfLocked: true) {
            sshagent(["openshift-bot"]) {
                stage("initialize") {
                    currentBuild.displayName = "${params.BUILD_VERSION} - ${params.ASSEMBLY} - #${currentBuild.number}"
                    buildlib.kinit()
                    buildlib.init_artcd_working_dir()
                }
                stage("verify-advisory-transition") {
                    def cmd = [
                        "artcd",
                        "-v",
                        "--working-dir=./artcd_working",
                        "--config=./config/artcd.toml",
                    ]
                    if (params.DRY_RUN) {
                        cmd += ["--dry-run"]
                    }
                    cmd += [
                        "verify-advisory-transition",
                        "--version=${params.BUILD_VERSION}",
                        "--assembly=${params.ASSEMBLY}",
                    ]
                    if (params.REPORT_TO_SLACK) {
                        cmd << "--report-to-slack"
                    }
                    if (params.REPORT_TO_MR) {
                        cmd << "--report-to-mr"
                    }
                    withCredentials([
                        file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                        string(credentialsId: 'art-bot-jenkins-gitlab', variable: 'GITLAB_TOKEN'),
                        string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                    ]) {
                        echo "Will run: ${cmd.join(' ')}"
                        sh(script: cmd.join(' '))
                    }
                }
            }
        }
    } finally {
        commonlib.safeArchiveArtifacts([
            "artcd_working/**/*.log",
            "artcd_working/**/*.yaml",
            "artcd_working/**/*.yml",
            "artcd_working/**/*.json",
        ])
        buildlib.cleanWorkspace()
    }
    }
}
}
