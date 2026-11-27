#!/usr/bin/env bash
# Sourced by local run scripts. Provides the popular-term viewer-key HMAC secret.
# A value from the environment or .env is kept. Otherwise an ephemeral random key is generated
# for this run only: duplicate-view markers then reset on the next run, which is fine locally.
# Never commit a real secret.

if [[ -z "${ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET:-}" ]]; then
  ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET="$(head -c 32 /dev/urandom | base64 | tr -d '\n')"
  export ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET
  echo "ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET is not set; using an ephemeral key for this run." >&2
fi
