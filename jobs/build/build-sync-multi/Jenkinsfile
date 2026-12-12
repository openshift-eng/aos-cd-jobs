#!/usr/bin/env groovy

node() {
    timestamps {

    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib
    def slacklib = commonlib.slacklib
    commonlib.describeJob("build-sync-multi", """
        <h2>Multi-architecture payload sync for 4.y images</h2>
        <b>Timing</b>: Usually automated via scheduled job. Human might use to manually trigger.

        Stream runs model an existing nightly (default: amd64:0). Overlay runs select builds
        directly from the assembly and its basis, with MULTI_MODEL left empty.
        Both produce multi-architecture payloads without single-architecture ImageStreams.

        For more details see the <a href="https://github.com/openshift-eng/aos-cd-jobs/blob/master/jobs/build/build-sync-multi/README.md" target="_blank">README</a>
    """)

    // Please update README.md if modifying parameter names or semantics
    properties([
        disableResume(),
        buildDiscarder(
          logRotator(
              artifactDaysToKeepStr: '30',
              daysToKeepStr: '30',
              numToKeepStr: '300',
          )
        ),
        [
            $class: 'ParametersDefinitionProperty',
            parameterDefinitions: [
                commonlib.suppressEmailParam(),
                commonlib.mockParam(),
                commonlib.ocpVersionParam('BUILD_VERSION', '4plus'),
                commonlib.artToolsParam(),
                string(
                    name: 'ASSEMBLY',
                    description: 'The name of an assembly to sync.',
                    defaultValue: "stream",
                    trim: true,
                ),
                string(
                    name: 'MULTI_MODEL',
                    description: 'Optional nightly to model. Empty defaults to amd64:0 for stream; overlays require empty.',
                    defaultValue: "",
                    trim: true,
                ),
                string(
                    name: 'DOOZER_DATA_PATH',
                    description: 'ocp-build-data fork to use (e.g. assembly definition in your own fork)',
                    defaultValue: "https://github.com/openshift-eng/ocp-build-data",
                    trim: true,
                ),
                booleanParam(
                    name        : 'EMERGENCY_IGNORE_ISSUES',
                    description : ['Ignore all issues with constructing payload.',
                                   'In gen-payload, viable will be true whatever is the case,',
                                   'allowing internal inconsistencies.',
                                   'Only supported for assemblies of type Stream.<br/>',
                                   '<b/>Do not use without approval.</b>'].join(' '),
                    defaultValue: false,
                ),
                string(
                    name: 'DOOZER_DATA_GITREF',
                    description: '(Optional) Doozer data path git [branch / tag / sha] to use',
                    defaultValue: "",
                    trim: true,
                ),
                booleanParam(
                    name        : 'DRY_RUN',
                    description : 'Run "oc" commands with the dry-run option set to true',
                    defaultValue: false,
                ),
                string(
                    name        : 'EXCLUDE_ARCHES',
                    description : '(Optional) List of problem arch(es) NOT to sync (aarch64, ppc64le, s390x, x86_64)',
                    defaultValue: "",
                    trim: true,
                ),
                booleanParam(
                    name        : 'EMBARGO_PERMIT_ACK',
                    description : 'WARNING: Only enable this if a payload containing embargoed build(s) is being promoted after embargo lift',
                    defaultValue: false,
                ),
                commonlib.enableTelemetryParam(),
                commonlib.telemetryEndpointParam(),
            ],
        ]
    ])  // Please update README.md if modifying parameter names or semantics

    commonlib.checkMock()

    stage("Initialize") {
        echo("Initializing ${params.BUILD_VERSION} multi sync: #${currentBuild.number}")
        currentBuild.displayName = "${BUILD_VERSION} - ${ASSEMBLY} [MULTI]"

        // doozer_working must be in WORKSPACE in order to have artifacts archived
        mirrorWorking = "${env.WORKSPACE}/MIRROR_working"
        buildlib.cleanWorkdir(mirrorWorking)

        if (params.DRY_RUN) {
            currentBuild.displayName += " [DRY_RUN]"
        }

        def arches
        withCredentials([
            string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
            file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
            string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
        ]) {
            arches = buildlib.branch_arches(
                "openshift-${params.BUILD_VERSION}", false,
                params.DOOZER_DATA_GITREF ?: '', params.DOOZER_DATA_PATH ?: ''
            ).toList()
        }
        if ( params.EXCLUDE_ARCHES ) {
            excludeArches = commonlib.parseList(params.EXCLUDE_ARCHES)
            currentBuild.displayName += " [EXCLUDE ${excludeArches.join(', ')}]"
            if ( !arches.containsAll(excludeArches) )
                error("Trying to exclude arch ${excludeArches} not present in known arches ${arches}")
            arches.removeAll(excludeArches)
        }

        if (currentBuild.description == null) {
            currentBuild.description = ""
        }
        currentBuild.description += "Arches: ${arches.join(', ')}<br>Model: ${params.MULTI_MODEL ?: 'assembly default'}"
    }

    stage("Version dumps") {
        buildlib.doozer "--version"
        buildlib.elliott "--version"
        buildlib.oc("version --client=true -o yaml")
    }

    stage ("build-sync-multi") {
        buildlib.init_artcd_working_dir()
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
            "build-sync-multi",
            "--version=${params.BUILD_VERSION}",
            "--assembly=${params.ASSEMBLY}",
        ]
        if (params.MULTI_MODEL) {
            cmd << "--multi-model=${params.MULTI_MODEL}"
        }
        cmd << "--data-path=${params.DOOZER_DATA_PATH}"
        if (params.EMERGENCY_IGNORE_ISSUES) {
            cmd << "--emergency-ignore-issues"
        }
        if (params.DOOZER_DATA_GITREF) {
            cmd << "--data-gitref=${params.DOOZER_DATA_GITREF}"
        }
        if (params.EXCLUDE_ARCHES) {
            cmd << "--exclude-arches=${commonlib.cleanCommaList(params.EXCLUDE_ARCHES)}"
        }
        if (params.EMBARGO_PERMIT_ACK) {
            cmd << "--embargo-permit-ack"
        }

        // Run pipeline
        echo "Will run ${cmd.join(' ')}"

        try {
            buildlib.withAppCiAsArtPublish() {
                withCredentials([
                    string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                    string(credentialsId: 'redis-server-password', variable: 'REDIS_SERVER_PASSWORD'),
                    string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
                    file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
                    string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
                    string(credentialsId: 'jenkins-service-account', variable: 'JENKINS_SERVICE_ACCOUNT'),
                    string(credentialsId: 'jenkins-service-account-token', variable: 'JENKINS_SERVICE_ACCOUNT_TOKEN'),
                    file(credentialsId: 'konflux-gcp-app-creds-prod', variable: 'GOOGLE_APPLICATION_CREDENTIALS'),
                    file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                ]) {
                    def envVars = ["BUILD_URL=${BUILD_URL}", "JOB_NAME=${JOB_NAME}"]
                    if (params.TELEMETRY_ENABLED) {
                        envVars << "TELEMETRY_ENABLED=1"
                        if (params.OTEL_EXPORTER_OTLP_ENDPOINT && params.OTEL_EXPORTER_OTLP_ENDPOINT != "") {
                            envVars << "OTEL_EXPORTER_OTLP_ENDPOINT=${params.OTEL_EXPORTER_OTLP_ENDPOINT}"
                        }
                    }
                    withEnv(envVars) {
                        sh(script: cmd.join(' '), returnStdout: true)
                    }
                }
            }

        } catch (err) {
            commonlib.email(
                    to: "aos-art-automation+failed-build-sync-multi@redhat.com",
                    from: "aos-art-automation@redhat.com",
                    replyTo: "aos-team-art@redhat.com",
                    subject: "Error during OCP ${params.BUILD_VERSION} multi build sync",
                    body: """
    There was an issue running build-sync-multi for OCP ${params.BUILD_VERSION}:

        ${err}
    """)
            throw (err)
        } finally {
            commonlib.safeArchiveArtifacts([
                "gen-payload-artifacts/*",
                "MIRROR_working/debug.log",
                "artcd_working/**/*.log",
            ])
            buildlib.cleanWorkspace()
        }
    } // stage build-sync-multi
    }
}

