# Multi-architecture build sync

`build-sync-multi` produces multi-architecture release payloads from existing
Konflux builds. It does not create single-architecture ImageStreams.

For `ASSEMBLY=stream`, `MULTI_MODEL` selects an existing nightly to model. Leaving
it empty uses `amd64:0`, preserving the scheduled stream behavior.

For an overlay assembly, leave `MULTI_MODEL` empty. Art-tools selects builds
directly from the overlay and its basis, runs normal consistency checks, and
updates only the overlay's private multi ImageStream in `ocp-multi-priv`.
Overlay runs require all configured architectures and reject `EXCLUDE_ARCHES`,
`EMERGENCY_IGNORE_ISSUES`, and `EMBARGO_PERMIT_ACK`.

Pass `DOOZER_DATA_PATH` and `DOOZER_DATA_GITREF` for the private build-data
repository and revision containing the overlay definition. The job supplies the
existing GitHub App and Jira credentials for validation. `ART_TOOLS_COMMIT`
selects the implementation revision as usual.

`DRY_RUN=true` on an overlay validates build selection and consistency without
publishing images or updating the ImageStream. A live run is still needed to
verify release-image creation and release-controller integration.
