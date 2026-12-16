# Testing with alternate build data

`DOOZER_DATA_PATH` selects the build-data repository. `DOOZER_DATA_GITREF`
selects a branch, tag, or commit in that repository; leave it empty to use
`openshift-${BUILD_VERSION}`.

Custom paths and nonempty refs require `DRY_RUN=true`. Live builds reject
overrides during initialization, before running the pipeline. The default
repository is `https://github.com/openshift-eng/ocp-build-data` (the `.git`
suffix is also accepted).

For example, to read the ART-produced RHCOS flag from ocp-build-data PR #15668:

| Parameter | Value |
| --- | --- |
| `BUILD_VERSION` | `5.1` |
| `DRY_RUN` | `true` |
| `DOOZER_DATA_PATH` | `https://github.com/locriandev/ocp-build-data` |
| `DOOZER_DATA_GITREF` | `feature/rhcos-from-konflux-5.1` |

The selected art-tools version must support `artcd gen-assembly --data-gitref`.
