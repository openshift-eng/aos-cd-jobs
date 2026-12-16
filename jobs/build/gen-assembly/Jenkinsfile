
node {
    timestamps {
    wrap([$class: "BuildUser"]) {
        checkout scm
        def buildlib = load("pipeline-scripts/buildlib.groovy")
        def commonlib = buildlib.commonlib

        commonlib.describeJob("gen-assembly", """
            <h2>Generate a recommended definition for an assembly based on a set of nightlies</h2>
            Find nightlies ready for release and define an assembly to add to <code>releases.yml</code>.
            See <code>doozer get-nightlies -h</code> to learn how nightlies are found.
            A pull request will be automatically created to add the generated assembly definition to releases.yml.
            It is the responsibility of the ARTist to review and merge the PR.
        """)

        properties(
            [
                disableResume(),
                buildDiscarder(
                    logRotator(
                        artifactDaysToKeepStr: "50",
                        daysToKeepStr: "50"
                        )),
                [
                    $class: "ParametersDefinitionProperty",
                    parameterDefinitions: [
                        commonlib.artToolsParam(),
                        commonlib.ocpVersionParam('BUILD_VERSION', '4plus'),
                        string(
                            name: "ASSEMBLY_NAME",
                            description: "The name of the proposed assembly (e.g. 4.9.12, ec.0, or art1234)",
                            trim: true
                        ),
                        string(
                            name: 'DOOZER_DATA_PATH',
                            description: 'ocp-build-data repository to use. Changing this requires DRY_RUN.',
                            defaultValue: "https://github.com/openshift-eng/ocp-build-data",
                            trim: true,
                        ),
                        string(
                            name: 'DOOZER_DATA_GITREF',
                            description: '(Optional, DRY_RUN only) ocp-build-data branch, tag, or commit. Empty uses openshift-BUILD_VERSION.',
                            defaultValue: "",
                            trim: true,
                        ),
                        string(
                            name: "DATE",
                            description: "(Optional) Leave empty to use auto-fetched release date. Intended release date. Format: YYYY-Mon-dd (example: 2050-Jan-01)",
                            trim: true
                        ),
                        string(
                            name: "NIGHTLIES",
                            description: "(Optional for public nightlies) List of nightlies to match with <code>doozer get-nightlies</code> (if empty, find latest). If preparing from private nightlies, provide the amd64 nightly as parameter, to match. The automation will find the corresponding nightlies for other arches.",
                            trim: true,
                        ),
                        booleanParam(
                            name: 'ALLOW_PENDING',
                            description: 'Match nightlies that have not completed tests',
                            defaultValue: false,
                        ),
                        booleanParam(
                            name: 'ALLOW_REJECTED',
                            description: 'Match nightlies that have failed their tests',
                            defaultValue: false,
                        ),
                        booleanParam(
                            name: 'GEN_MICROSHIFT',
                            description: 'Create microshift entry for named release based on request',
                            defaultValue: false,
                        ),
                        booleanParam(
                            name: 'IGNORE_NON_X86',
                            description: 'When non x86_64 arch are inconsistent with x86_64 nightly, ignore them and only honor the x86_64 nightly. Default is to use only x86_64; uncheck to require all architectures.',
                            defaultValue: true,
                        ),
                        booleanParam(
                            name: 'ALLOW_INCONSISTENCY',
                            description: 'Allow matching nightlies built from matching commits but with inconsistent RPMs',
                            defaultValue: false,
                        ),
                        booleanParam(
                            name: 'CUSTOM',
                            description: 'Custom assemblies are not for official release. They can, for example, not have all required arches for the group.',
                            defaultValue: false,
                        ),
                        string(
                            name: 'LIMIT_ARCHES',
                            description: '(Optional) Limit included arches to this list. Valid values are (aarch64, ppc64le, s390x, x86_64)',
                            defaultValue: "",
                            trim: true,
                        ),
                        string(
                            name: 'IN_FLIGHT_PREV',
                            description: '[Optional] Leave empty to use auto-fetched in-flight version. This is the in-flight release version of previous minor version of OCP. If there is no in-flight release, use "none".',
                            defaultValue: "",
                            trim: true,
                        ),
                        string(
                            name: 'PREVIOUS',
                            description: '[Optional] Leave empty to use suggested previous. "none" for no previous. Otherwise, follow item #6 "PREVIOUS" of the following doc for instructions on how to fill this field:\nhttps://mojo.redhat.com/docs/DOC-1201843#jive_content_id_Completing_a_4yz_release',
                            defaultValue: "",
                            trim: true,
                        ),
                        booleanParam(
                            name: "DRY_RUN",
                            description: "Take no action, just echo what the job would have done.",
                            defaultValue: false
                        ),
                        booleanParam(
                            name: "TRIGGER_BUILD_SYNC",
                            description: "Automatically trigger Konflux build sync against the created PR",
                            defaultValue: true
                        ),
                        booleanParam(
                            name: "SKIP_GET_NIGHTLIES",
                            description: "Skip checking for consistent nightlies and proceed with the ones provided in the NIGHTLIES parameter",
                            defaultValue: false
                        ),
                        commonlib.mockParam(),
                    ]
                ],
            ]
        )

        commonlib.checkMock()
        stage("initialize") {
            currentBuild.displayName += " - ${params.BUILD_VERSION} - ${params.ASSEMBLY_NAME}"
            if (!params.ASSEMBLY_NAME) {
                error('ASSEMBLY_NAME is required.')
            }
            def dataPath = params.DOOZER_DATA_PATH?.trim() ?: 'https://github.com/openshift-eng/ocp-build-data'
            def normalizedDataPath = dataPath.replaceAll('/+$', '').replaceAll(/\.git$/, '')
            if (!params.DRY_RUN && (params.DOOZER_DATA_GITREF?.trim() ||
                    normalizedDataPath != 'https://github.com/openshift-eng/ocp-build-data')) {
                error('Custom DOOZER_DATA_PATH or DOOZER_DATA_GITREF requires DRY_RUN=true.')
            }
        }

        stage("gen-assembly") {
            buildlib.cleanWorkdir("./artcd_working")
            sh "mkdir -p ./artcd_working"
            def cmd = [
                "artcd",
                "-v",
                "--working-dir=./artcd_working",
                "--config", "./config/artcd.toml",
            ]

            if (params.DRY_RUN) {
                cmd << "--dry-run"
            }
            cmd += [
                "gen-assembly",
                "--data-path", params.DOOZER_DATA_PATH?.trim() ?: 'https://github.com/openshift-eng/ocp-build-data',
                "--build-system", "konflux",
                "-g", "openshift-$params.BUILD_VERSION",
                "--assembly", params.ASSEMBLY_NAME,
            ]
            if (params.DOOZER_DATA_GITREF?.trim()) {
                cmd << "--data-gitref=${params.DOOZER_DATA_GITREF.trim()}"
            }
            if (params.LIMIT_ARCHES) {
                for (arch in params.LIMIT_ARCHES.split("[,\\s]+")) {
                    cmd << "--arch" << arch.trim()
                }
            }
            if (params.NIGHTLIES) {
                for (nightly in params.NIGHTLIES.split("[,\\s]+")) {
                    cmd << "--nightly" << nightly.trim()
                }
            }
            if (params.DATE) {
                cmd << "--date" << params.DATE
            }
            if (params.ALLOW_PENDING) {
                cmd << "--allow-pending"
            }
            if (params.ALLOW_REJECTED) {
                cmd << "--allow-rejected"
            }
            if (params.GEN_MICROSHIFT) {
                cmd << "--gen-microshift"
            }
            if (params.IGNORE_NON_X86) {
                cmd << "--ignore-non-x86-nightlies"
            }
            if (params.ALLOW_INCONSISTENCY) {
                cmd << "--allow-inconsistency"
            }
            if (params.CUSTOM) {
                cmd << "--custom"
            }
            if (params.IN_FLIGHT_PREV) {
                cmd << "--in-flight=${params.IN_FLIGHT_PREV}"
            }
            if (params.PREVIOUS) {
                if (params.PREVIOUS != 'none') {
                    for (previous in params.PREVIOUS.split("[,\\s]+")) {
                        cmd << "--previous" << previous.trim()
                    }
                }
            } else {
                cmd << "--auto-previous"
            }
            if (params.TRIGGER_BUILD_SYNC) {
                cmd << "--auto-trigger-build-sync"
            }
            if (params.SKIP_GET_NIGHTLIES) {
                cmd << "--skip-get-nightlies"
            }

            buildlib.withAppCiAsArtPublish() {
                withCredentials([
                    string(credentialsId: 'art-bot-slack-token', variable: 'SLACK_BOT_TOKEN'),
                    string(credentialsId: 'openshift-art-build-bot-app-id', variable: 'GITHUB_APP_ID'),
                    file(credentialsId: 'openshift-art-build-bot-private-key.pem', variable: 'GITHUB_APP_PRIVATE_KEY_PATH'),
                    string(credentialsId: 'jenkins-service-account', variable: 'JENKINS_SERVICE_ACCOUNT'),
                    string(credentialsId: 'jenkins-service-account-token', variable: 'JENKINS_SERVICE_ACCOUNT_TOKEN'),
                    file(credentialsId: 'konflux-gcp-app-creds-prod', variable: 'GOOGLE_APPLICATION_CREDENTIALS'),
                    string(credentialsId: 'redis-server-password', variable: 'REDIS_SERVER_PASSWORD'),
                    file(credentialsId: 'quay-auth-file', variable: 'QUAY_AUTH_FILE'),
                ]) {
                    withEnv(["BUILD_URL=${BUILD_URL}"]) {
                        try {
                            commonlib.shell(script: cmd.join(' '))
                        } catch (err) {
                            throw err
                        } finally {
                            commonlib.safeArchiveArtifacts([
                                "artcd_working/**/*.log",
                            ])
                        }
                    }
                }
            }
        }
    }
    }
}
