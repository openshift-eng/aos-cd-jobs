#!/usr/bin/env groovy

timeout(activity: true, time: 3, unit: 'HOURS') {
node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib

    commonlib.describeJob("verify-stage-testing", """
        Trigger and poll a stage testing Prow job for an OCP assembly.
        Calls artcd verify-stage-testing which:
        1. Checks if the stage-testing-success label already exists on the shipment MR
        2. Triggers the Prow job via Gangway API (if label not present)
        3. Polls until the job reaches a terminal state
        4. Adds the stage-testing-success label on success
    """)

    properties(
        [
            disableResume(),
            buildDiscarder(
                logRotator(
                    artifactDaysToKeepStr: '30',
                    daysToKeepStr: '30')),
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
                    string(
                        name: 'ASSEMBLY',
                        description: 'Assembly name to verify (e.g. 4.22.9)',
                        defaultValue: "",
                        trim: true,
                    ),
                ]
            ],
        ]
    )

    if (currentBuild.description == null) {
        currentBuild.description = ""
    }

    try {

    lock(resource: "verify-stage-testing-${params.BUILD_VERSION}-${params.ASSEMBLY}", skipIfLocked: true) {
        sshagent(["openshift-bot"]) {
            stage("initialize") {
                currentBuild.displayName = "${params.BUILD_VERSION} - ${params.ASSEMBLY} - #${currentBuild.number}"
            }

            stage("verify-stage-testing") {
                def cmd = [
                    "artcd",
                    "-v",
                    "--working-dir=./artcd_working",
                    "--config=./config/artcd.toml",
                ]
                cmd += [
                    "verify-stage-testing",
                    "--version=${params.BUILD_VERSION}",
                    "--assembly=${params.ASSEMBLY}",
                ]
                if (params.REPORT_TO_SLACK) {
                    cmd << "--report-to-slack"
                }
                if (params.REPORT_TO_MR) {
                    cmd << "--report-to-mr"
                }

                buildlib.withAppCiAsArtPublish() {
                    withCredentials([
                        string(credentialsId: 'art-bot-jenkins-gitlab', variable: 'GITLAB_TOKEN'),
                        string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                        string(credentialsId: 'art-gangway-token', variable: 'GANGWAY_TOKEN'),
                    ]) {
                        withEnv(["BUILD_URL=${BUILD_URL}", "JOB_NAME=${JOB_NAME}"]) {
                            buildlib.init_artcd_working_dir()
                            echo "Will run: ${cmd.join(' ')}"
                            sh(script: cmd.join(' '))
                        }
                    }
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
