#!/usr/bin/env groovy

timeout(activity: true, time: 2, unit: 'HOURS') {
node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib

    commonlib.describeJob("verify-cdn-push", """
        Trigger CDN staging push for release advisories and poll until complete.
        Calls artcd verify-cdn-push which:
        1. Triggers CDN staging push for rpm and rhcos advisories via Errata API
        2. Polls until all push jobs reach COMPLETE status or timeout
        3. Fail fast on hard errors (API exceptions, FAILED push jobs)
        4. Keep polling on blocking advisory dependencies
    """)

    properties(
        [
            disableResume(),
            disableConcurrentBuilds(),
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
                    string(
                        name: 'UPSTREAM_BUILD_URL',
                        description: '(Optional) URL of the build that triggered this CDN push; supplied automatically by artcd',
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
    def upstreamBuildUrl = params.UPSTREAM_BUILD_URL?.trim()
    if (upstreamBuildUrl?.startsWith('https://') || upstreamBuildUrl?.startsWith('http://')) {
        def escapedUpstreamBuildUrl = upstreamBuildUrl.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;').replace("'", '&#39;')
        currentBuild.description += "CDN push triggered by <a href=\"${escapedUpstreamBuildUrl}\">${escapedUpstreamBuildUrl}</a><br>"
    }

    try {

    sshagent(["openshift-bot"]) {
        stage("initialize") {
            currentBuild.displayName = "${params.BUILD_VERSION} - ${params.ASSEMBLY} - #${currentBuild.number}"
            buildlib.kinit()
        }

        stage("verify-cdn-push") {
            def cmd = [
                "artcd",
                "-v",
                "--working-dir=./artcd_working",
                "--config=./config/artcd.toml",
            ]
            cmd += [
                "verify-cdn-push",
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
