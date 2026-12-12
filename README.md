# Manual OpenShift overlay scan

This job discovers active `type: overlay` assemblies in the selected group's
`releases.yml` and runs the existing Konflux source scan for each assembly.
Changed components trigger `ocp4-konflux` with that overlay assembly. Groups with
overlays disabled and groups without active overlays finish without triggering work.
The job has no cron or upstream trigger. `DRY_RUN` defaults to `true`.

Assembly discovery, rollout/Jira gates, locks, and build dispatch live in art-tools.
The Jenkinsfile supplies the existing scan parameters and authentication. The same
Python command can be invoked by a future Tekton runner.

Requires the overlay implementation and `beta:konflux:ocp4-scan-overlays` command in
[art-tools#4169](https://github.com/openshift-eng/art-tools/pull/4169). Until that PR
lands, select its branch with `ART_TOOLS_COMMIT`.

## Example manual test

| Parameter | Value |
| --- | --- |
| `VERSION` | `4.14` |
| `ART_TOOLS_COMMIT` | `ashwindasr@codex-art27460-overlay-rollout-gates` |
| `DOOZER_DATA_PATH` | `https://github.com/openshift-priv/ocp-build-data` |
| `DOOZER_DATA_GITREF` | `<private pilot branch>` |
| `DRY_RUN` | `true` |
| `MOCK` | `false` |
| `IMAGE_LIST` | Leave empty to load the full group |
| `SKIP_RPMS` | `true` (optional) |
| `SKIP_PLASHET_CHECKS` | `true` to scan before overlay plashets exist (defaults to `false`) |

Keep overlay definitions and pins in private build data. There is no `ASSEMBLY` parameter: all active
overlays are discovered from that checkout, and normal `stream` is never scanned
by this job. Discovery pins the private build-data commit. The same repository and
revision flow through build, plashet, bundle/FBC, and build-sync child jobs.
These jobs bind the existing Jira credential for overlay validation; multi-sync
also uses the selected repository and revision for its initial architecture lookup.

`SKIP_PLASHET_CHECKS` passes `--skip-plashet-checks` to art-tools. It skips image
and RHCOS RPM freshness checks that read plashet metadata. Image source/dependency
checks and RHCOS container version comparisons still run. This does not change
plashet creation in downstream builds (`SKIP_PLASHETS` on `ocp4-konflux`).

## Before

The existing scan job requires an explicit assembly name.

## After

One manual invocation discovers and scans the group's active overlays. Per-overlay
failures are reported after the remaining overlays have been attempted. Dry runs
perform source checks without triggering builds or build-sync jobs.
