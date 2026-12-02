#!/usr/bin/env groovy

timeout(activity: true, time: 30, unit: 'MINUTES') {
node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib

    commonlib.describeJob("verify-release", """
        Run post-release verification checks against an OCP assembly.
        Calls artcd verify-release which runs verification steps
        (cdn-push, signatures, image-grades, payload, qe-qualifier,
        security-alerts, kernel-tag, cve-trackers) in parallel
        and reports pass/fail for each step.
        After successful verification, adds verify-release-success to the shipment MR.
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
                    commonlib.dryrunParam(),
                    string(
                        name: 'ASSEMBLY',
                        description: 'Assembly name to verify (e.g. 4.19.42)',
                        defaultValue: "",
                        trim: true,
                    ),
                    string(
                        name: 'SKIP_STEPS',
                        description: '(Optional) Comma-separated list of steps to skip: cdn-push, csv-versions, signatures, image-grades, payload, qe-qualifier, security-alerts, kernel-tag, cve-trackers, stage-testing, shipment-label',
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

    lock(resource: "verify-release-${params.BUILD_VERSION}-${params.ASSEMBLY}", skipIfLocked: true) {
        sshagent(["openshift-bot"]) {
            stage("initialize") {
                currentBuild.displayName = "${params.BUILD_VERSION} - ${params.ASSEMBLY} - #${currentBuild.number}"
                buildlib.kinit()
            }

            stage("verify-release") {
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
                    "verify-release",
                    "--version=${params.BUILD_VERSION}",
                    "--assembly=${params.ASSEMBLY}",
                ]
                if (params.REPORT_TO_SLACK) {
                    cmd << "--report-to-slack"
                }
                if (params.REPORT_TO_MR) {
                    cmd << "--report-to-mr"
                }
                if (params.SKIP_STEPS) {
                    for (step in params.SKIP_STEPS.split("[,\\s]+")) {
                        cmd << "--skip=${step.trim()}"
                    }
                }

                buildlib.withAppCiAsArtPublish() {
                    withCredentials([
                        string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
                        string(credentialsId: 'openshift-bot-token', variable: 'GITHUB_TOKEN'),
                        string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
                        file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
                        file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                        string(credentialsId: 'art-bot-jenkins-gitlab', variable: 'GITLAB_TOKEN'),
                        string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                    ]) {
                        withEnv(["BUILD_URL=${BUILD_URL}", "JOB_NAME=${JOB_NAME}", 'DOOZER_DB_NAME=art_dash']) {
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
