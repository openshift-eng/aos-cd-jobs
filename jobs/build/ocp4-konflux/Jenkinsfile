#!/usr/bin/env groovy

import org.jenkinsci.plugins.workflow.steps.FlowInterruptedException

timeout(activity: true, time: 3, unit: 'HOURS') {
node {
    timestamps {
    checkout scm
    def buildlib = load("pipeline-scripts/buildlib.groovy")
    def commonlib = buildlib.commonlib
    def slacklib = commonlib.slacklib

    commonlib.describeJob("ocp4-konflux", """
        Build OCP 4 images with Konflux
    """)

    // Expose properties for a parameterized build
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
                    commonlib.dryrunParam(),
                    commonlib.mockParam(),
                    commonlib.artToolsParam(),
                    commonlib.ocpVersionParam('BUILD_VERSION', '4plus'),
                    booleanParam(
                        name: 'IGNORE_LOCKS',
                        description: 'Do not wait for other builds in this version to complete (use only if you know they will not conflict)',
                        defaultValue: false
                    ),
                    booleanParam(
                        name: 'IGNORE_AUTOMATION_FREEZE',
                        description: 'Ignore global and group freeze_automation policy for this run; build locks still apply',
                        defaultValue: false,
                    ),
                    string(
                        name: 'PLR_TEMPLATE_COMMIT',
                        description: '(Optional) Override the Pipeline Run template commit from openshift-priv/art-konflux-template; Format is ghuser@commitish e.g. jupierce@covscan-to-podman-2',
                        defaultValue: "",
                        trim: true,
                    ),
                    string(
                        name: 'ASSEMBLY',
                        description: 'The name of an assembly to rebase & build for. If assemblies are not enabled in group.yml, this parameter will be ignored',
                        defaultValue: "test",
                        trim: true,
                    ),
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
                    choice(
                        name: 'IMAGE_BUILD_STRATEGY',
                        description: 'Which images are candidates for building? "only/except" refer to list below',
                        choices: [
                            "only",
                            "none",
                            "all",
                            "except"
                        ].join("\n")
                    ),
                    string(
                        name: 'IMAGE_LIST',
                        description: '(Optional) Comma/space-separated list to include/exclude per IMAGE_BUILD_STRATEGY (e.g. logging-kibana5,openshift-jenkins-2)',
                        defaultValue: "",
                        trim: true,
                    ),
                    choice(
                        name: 'RPM_BUILD_STRATEGY',
                        description: 'Which RPMs are candidates for building? "only/except" refer to list below',
                        choices: [
                            "none",
                            "only",
                            "all",
                            "except",
                        ].join("\n")
                    ),
                    string(
                        name: 'RPM_LIST',
                        description: '(Optional) Comma/space-separated list to include/exclude per RPM_BUILD_STRATEGY (e.g. openshift-ansible,openshift-clients)',
                        defaultValue: "",
                        trim: true,
                    ),
                    string(
                        name: 'BUILD_PRIORITY',
                        description: "Use default 'auto', to let doozer decide. If not, set a value from 1 (highest priority) to 10 (lowest priority).",
                        defaultValue: 'auto',
                        trim: true,
                    ),
                    booleanParam(
                        name: 'USE_MASS_REBUILD_LOCKS',
                        description: 'Allow mass rebuilds to run with locks (i.e. only one OCP y-stream can mass rebuild at a time)',
                        defaultValue: false,
                    ),
                    booleanParam(
                        name: 'SKIP_PLASHETS',
                        description: 'Do not build plashets (for example to save time when running multiple builds against test assembly)',
                        defaultValue: true,
                    ),
                    string(
                            name: 'LIMIT_ARCHES',
                            description: '(Optional) Limit included arches to this list. Valid values are (aarch64, ppc64le, s390x, x86_64)',
                            defaultValue: "",
                            trim: true,
                    ),
                    booleanParam(
                        name: 'SKIP_REBASE',
                        description: '(For testing) Skip the rebase step',
                        defaultValue: false
                    ),
                    booleanParam(
                        name: 'SKIP_BUNDLE_BUILD',
                        description: '(For testing) Skip the OLM bundle build step',
                        defaultValue: false,  // Default to true until we believe bundle build is stable.
                    ),
                    booleanParam(
                        name: 'SKIP_EC_VERIFY',
                        description: 'Skip Enterprise Contract verification for built images',
                        defaultValue: false,
                    ),
                    booleanParam(
                        name: 'SKIP_POST_BUILD',
                        description: 'Skip post-build callbacks for all images',
                        defaultValue: false,
                    ),
                    booleanParam(
                        name: 'SKIP_NODE_IMAGE_POST_BUILD_OPS',
                        description: 'DEPRECATED alias for SKIP_POST_BUILD; retained for one transition window, will be removed',
                        defaultValue: false,
                    ),
                    booleanParam(
                        name: 'SKIP_BUILD_SYNC',
                        description: 'Skip payload sync after the build (build-sync-multi for overlays, build-sync-konflux otherwise)',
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
                    commonlib.enableTelemetryParam(),
                    commonlib.telemetryEndpointParam(),
                ]
            ],
        ]
    )

    commonlib.checkMock()

    if (currentBuild.description == null) {
        currentBuild.description = ""
    }
    sshagent(["openshift-bot"]) {
        stage("initialize") {
            currentBuild.displayName = "#${currentBuild.number}"
        }

        stage("ocp4") {
            // artcd command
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
                "beta:ocp4-konflux",
                "--version=${params.BUILD_VERSION}",
                "--assembly=${params.ASSEMBLY}",
            ]
            if (params.DOOZER_DATA_PATH) {
                cmd << "--data-path=${params.DOOZER_DATA_PATH}"
            }
            if (params.DOOZER_DATA_GITREF) {
                cmd << "--data-gitref=${params.DOOZER_DATA_GITREF}"
            }
            if (params.SKIP_PLASHETS) {
                cmd << "--skip-plashets"
            }
            if (params.LIMIT_ARCHES) {
                for (arch in params.LIMIT_ARCHES.split("[,\\s]+")) {
                    cmd << "--arch" << arch.trim()
                }
            }
            if (params.PLR_TEMPLATE_COMMIT) {
                cmd << "--plr-template=${params.PLR_TEMPLATE_COMMIT}"
            }
            cmd += [
                "--image-build-strategy=${params.IMAGE_BUILD_STRATEGY}",
                "--image-list=${commonlib.cleanCommaList(params.IMAGE_LIST)}",
                "--rpm-build-strategy=${RPM_BUILD_STRATEGY}",
                "--rpm-list=${commonlib.cleanCommaList(params.RPM_LIST)}"
            ]
            if (params.SKIP_REBASE) {
                cmd << "--skip-rebase"
            }
            if (params.IGNORE_LOCKS) {
                cmd << "--ignore-locks"
            }
            if (params.IGNORE_AUTOMATION_FREEZE) {
                cmd << "--ignore-automation-freeze"
            }
            if (params.SKIP_BUNDLE_BUILD) {
                cmd << "--skip-bundle-build"
            }
            if (params.SKIP_EC_VERIFY) {
                cmd << "--skip-ec-verify"
            }
            if (params.SKIP_POST_BUILD || params.SKIP_NODE_IMAGE_POST_BUILD_OPS) {
                cmd << "--skip-post-build"
            }
            if (params.SKIP_BUILD_SYNC || (params.NETWORK_MODE && params.NETWORK_MODE != "")) {
                cmd << "--skip-build-sync-konflux"
            }
            if (params.BUILD_PRIORITY) {
               cmd << "--build-priority=${params.BUILD_PRIORITY}"
            }
            if (params.USE_MASS_REBUILD_LOCKS) {
               cmd << "--use-mass-rebuild-locks"
            }
            if (params.NETWORK_MODE && params.NETWORK_MODE != "") {
                cmd << "--network-mode=${params.NETWORK_MODE}"
            }

            // Needed to detect manual builds
                wrap([$class: 'BuildUser']) {
                        builderEmail = env.BUILD_USER_EMAIL
                }

            buildlib.withAppCiAsArtPublish() {
                withCredentials([
                            string(credentialsId: 'jenkins-service-account', variable: 'JENKINS_SERVICE_ACCOUNT'),
                            string(credentialsId: 'jenkins-service-account-token', variable: 'JENKINS_SERVICE_ACCOUNT_TOKEN'),
                            file(credentialsId: 'konflux-bot-0-ocp-art-tenant-sa', variable: 'KONFLUX_SA_KUBECONFIG'),
                            string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                            string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
                            string(credentialsId: 'openshift-bot-token', variable: 'GITHUB_TOKEN'),
                            string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
                            file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
                            string(credentialsId: 'redis-server-password', variable: 'REDIS_SERVER_PASSWORD'),
                            file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                            file(credentialsId: 'art-rhcos-images-sa', variable: 'RHCOS_QUAY_AUTH_FILE'),
                            file(credentialsId: 'creds_registry.redhat.io', variable: 'KONFLUX_OPERATOR_INDEX_AUTH_FILE'),
                            file(credentialsId: 'konflux-gcp-app-creds-prod', variable: 'GOOGLE_APPLICATION_CREDENTIALS'),
                            usernamePassword(credentialsId: 'art_to_ci_promotion_robot--qci', usernameVariable: 'QCI_USER', passwordVariable: 'QCI_PASSWORD'),
                ]){
                    def envVars = ["BUILD_USER_EMAIL=${builderEmail?: ''}", "BUILD_URL=${BUILD_URL}", "JOB_NAME=${JOB_NAME}", 'DOOZER_DB_NAME=art_dash']
                    if (params.TELEMETRY_ENABLED) {
                        envVars << "TELEMETRY_ENABLED=1"
                        if (params.OTEL_EXPORTER_OTLP_ENDPOINT && params.OTEL_EXPORTER_OTLP_ENDPOINT != "") {
                            envVars << "OTEL_EXPORTER_OTLP_ENDPOINT=${params.OTEL_EXPORTER_OTLP_ENDPOINT}"
                        }
                    }
                    withEnv(envVars) {
                        buildlib.init_artcd_working_dir()
                        try {
                            sh(script: cmd.join(' '))
                        } catch (FlowInterruptedException err) {
                            currentBuild.result = "ABORTED"
                        } catch (err) {
                            // If any image build/push failures occurred, mark the job run as unstable
                            currentBuild.result = "UNSTABLE"
                        }
                    }
                }
            }
        }

        stage("terminate") {
            commonlib.safeArchiveArtifacts([
                "artcd_working/**/*.log",
                "artcd_working/doozer_working/*.yaml",
                "artcd_working/doozer_working/*.yml",
            ])
            buildlib.cleanWorkspace()
        }
    }
    }
}
}
