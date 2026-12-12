node() {
    timestamps {
    checkout scm
    def buildlib = load('pipeline-scripts/buildlib.groovy')
    def commonlib = buildlib.commonlib
    commonlib.describeJob("build-fbc", """
        <h2>Build FBC segments for OLM operators on Konflux</h2>
    """)

    properties([
        disableResume(),
        buildDiscarder(logRotator(daysToKeepStr: '30')),
        [
            $class: 'ParametersDefinitionProperty',
            parameterDefinitions: [
                commonlib.artToolsParam(),
                string(
                    name: 'BUILD_VERSION',
                    description: 'For example, 4.19 (for OCP), 1.6.3 (for OADP)',
                    trim: true,
                ),
                string(
                    name: 'GROUP',
                    description: '(Optional) The group to be used, by default it will be assumed to be openshift-<version>',
                    trim: true,
                ),
                string(
                    name: 'ASSEMBLY',
                    description: 'Assembly name.',
                    defaultValue: "stream",
                    trim: true,
                ),
                string(
                    name: 'DOOZER_DATA_PATH',
                    description: 'ocp-build-data fork to use (e.g. test customizations on your own fork)',
                    defaultValue: "https://github.com/openshift-eng/ocp-build-data",
                    trim: true,
                ),
                string(
                    name: 'OCP_TARGET_VERSION',
                    description: '(Optional) OADP operators, for example, need to be built on multiple OCP versions. This option is not applicable for OCP builds',
                    trim: true,
                ),
                string(
                    name: 'DOOZER_DATA_GITREF',
                    description: '(Optional) Doozer data path git [branch / tag / sha] to use',
                    defaultValue: "",
                    trim: true,
                ),
                string(
                    name: 'PLR_TEMPLATE_COMMIT',
                    description: '(Optional) Override the Pipeline Run template commit from openshift-priv/art-konflux-template; Format is ghuser@commitish e.g. jupierce@covscan-to-podman-2',
                    defaultValue: "",
                    trim: true,
                ),
                string(
                    name: 'OPERATOR_NVRS',
                    description: '(Optional) List **only** the operator NVRs you want to build bundles for, everything else gets ignored. The operators should not be mode:disabled/wip in ocp-build-data',
                    defaultValue: "",
                    trim: true,
                ),
                booleanParam(
                    name: 'IGNORE_LOCKS',
                    description: 'Do not wait for other builds in this version to complete (use only if you know they will not conflict)',
                    defaultValue: false
                ),
                booleanParam(
                    name: 'RESET_TO_PROD',
                    description: 'Reset FBC builds to the latest production version',
                    defaultValue: true, // Default to true for safety
                ),
                booleanParam(
                    name: 'SKIP_REBASE',
                    description: 'Build existing FBC source without resetting to production or rebasing',
                    defaultValue: false,
                ),
                booleanParam(
                    name: 'SKIP_CHECKS',
                    description: 'Skip all post build checks in the pipeline',
                    defaultValue: false,
                ),
                string(
                    name: 'ONLY',
                    description: '(Optional) List **only** the operators you want '  +
                                 'to build, everything else gets ignored.\n'         +
                                 'Format: Comma and/or space separated list of brew '+
                                 'packages (e.g.: cluster-nfd-operator-container)\n' +
                                 'Leave empty to build all (except EXCLUDE, if defined)',
                    defaultValue: '',
                    trim: true,
                ),
                string(
                    name: 'EXCLUDE',
                    description: '(Optional) List the operators you **don\'t** want ' +
                                 'to build, everything else gets built.\n'            +
                                 'Format: Comma and/or space separated list of brew ' +
                                 'packages (e.g.: cluster-nfd-operator-container)\n'  +
                                 'Leave empty to build all (or ONLY, if defined)',
                    defaultValue: '',
                    trim: true,
                ),
                booleanParam(
                    name: 'FORCE_BUILD',
                    description: 'Force rebase and build even if fbc build(s) already exist',
                    defaultValue: false,
                ),
                booleanParam(
                    name: 'INSERT_MISSING_ENTRY',
                    description: 'Insert the new bundle entry in version order instead of appending. Use this to fix missing entries that were removed from the catalog.',
                    defaultValue: false,
                ),
                booleanParam(
                    name: 'DRY_RUN',
                    description: 'Just show what would happen, without actually executing the steps',
                    defaultValue: false,
                ),
                booleanParam(
                    name: 'MOCK',
                    description: 'Pick up changed job parameters and then exit',
                    defaultValue: false,
                ),
            ], // parameterDefinitions
        ], // ParametersDefinitionProperty
    ]) // properties

    commonlib.checkMock()

    def operator_nvrs = []
    def only = []
    def exclude = []

    stage('Set build info') {
        operator_nvrs = commonlib.parseList(params.OPERATOR_NVRS)
        only = commonlib.parseList(params.ONLY)
        exclude = commonlib.parseList(params.EXCLUDE)
        currentBuild.displayName += " (${params.BUILD_VERSION})"

        if (params.ASSEMBLY && params.ASSEMBLY != "stream") {
            currentBuild.displayName += " - assembly ${params.ASSEMBLY}"
        }
    }

    stage('Build FBC artifacts') {
        script {
            // Prepare working dirs
            buildlib.init_artcd_working_dir()
            def doozer_working = "${WORKSPACE}/doozer_working"
            buildlib.cleanWorkdir(doozer_working)

            // Create artcd command
            withCredentials([
                string(credentialsId: 'redis-server-password', variable: 'REDIS_SERVER_PASSWORD'),
                string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                string(credentialsId: 'art-bot-jenkins-gitlab', variable: 'GITLAB_TOKEN'),
                file(credentialsId: 'konflux-bot-0-ocp-art-tenant-sa', variable: 'KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-oadp-tenant-sa', variable: 'OADP_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-mtc-tenant-sa', variable: 'MTC_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-mta-tenant-sa', variable: 'MTA_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-logging-tenant-sa', variable: 'LOGGING_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-acm-tenant-sa', variable: 'ACM_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-oap-tenant-sa', variable: 'OAP_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-quay-tenant-sa', variable: 'QUAY_KONFLUX_SA_KUBECONFIG'),
                file(credentialsId: 'konflux-bot-0-art-rhosdt-tenant-sa', variable: 'RHOSDT_KONFLUX_SA_KUBECONFIG'),
                string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
                file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
                string(credentialsId: 'jira-bot-token', variable: 'JIRA_TOKEN'),
                file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                file(credentialsId: 'konflux-gcp-app-creds-prod', variable: 'GOOGLE_APPLICATION_CREDENTIALS'),
                file(credentialsId: 'creds_registry.redhat.io', variable: 'KONFLUX_OPERATOR_INDEX_AUTH_FILE'),
            ]) {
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
                    "build-fbc",
                    "--version=${params.BUILD_VERSION}",
                    "--assembly=${params.ASSEMBLY}",
                    "--data-path=${params.DOOZER_DATA_PATH}",
                    "--data-gitref=${params.DOOZER_DATA_GITREF}",
                ]
                if (params.GROUP)
                    cmd << "--group=${params.GROUP}"
                if (only)
                    cmd << "--only=${only.join(',')}"
                if (exclude)
                    cmd << "--exclude=${exclude.join(',')}"
                if (operator_nvrs)
                    cmd << "--operator-nvrs=${operator_nvrs.join(',')}"
                if (params.SKIP_REBASE)
                    cmd << "--skip-rebase"
                if (params.SKIP_CHECKS)
                    cmd << "--skip-checks"
                if (params.IGNORE_LOCKS)
                    cmd << "--ignore-locks"
                if (params.RESET_TO_PROD)
                    cmd << "--reset-to-prod"
                else
                    cmd << "--no-reset-to-prod"
                if (env.KONFLUX_OPERATOR_INDEX_AUTH_FILE)
                    cmd << "--prod-registry-auth=${env.KONFLUX_OPERATOR_INDEX_AUTH_FILE}"
                if (params.FORCE_BUILD)
                    cmd << "--force"
                if (params.INSERT_MISSING_ENTRY)
                    cmd << "--insert-missing-entry"
                if (params.OCP_TARGET_VERSION)
                    cmd << "--major-minor=${params.OCP_TARGET_VERSION}"
                if (params.PLR_TEMPLATE_COMMIT)
                    cmd << "--plr-template=${params.PLR_TEMPLATE_COMMIT}"

                // Run pipeline
                timeout(activity: true, time: 360, unit: 'MINUTES') {
                    echo "Will run ${cmd.join(' ')}"
                    withEnv(["BUILD_URL=${env.BUILD_URL}"]) {
                        try {
                            sh(script: cmd.join(' '), returnStdout: true)
                        } catch (err) {
                            throw err
                        } finally {
                            commonlib.safeArchiveArtifacts([
                                "artcd_working/**/*.log",
                                "artcd_working/**/*.yaml",
                            ])
                            buildlib.cleanWorkspace()
    }
                        }
                    } // withEnv
                } // timeout
            } // withCredentials
        } // script
    } //stage
} // node
