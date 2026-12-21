# Conforma verification

`BUILD_LIST` accepts comma-separated image NVRs. By default, only successful
Konflux build records are eligible.

Set `ALLOW_FAILED=true` to also consider terminal failed image build records,
including `its_error`, when retrying verification. This passes `--allow-failed`
to `artcd build-conforma-verify`. Pending records remain excluded. The option
does not change latest-build discovery or bundle/FBC selection, and does not
mark the original build record successful.

The art-tools revision used by the job must support `--allow-failed`.
