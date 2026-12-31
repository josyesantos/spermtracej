#!/bin/sh
set -eu
umask 077
cd "$(dirname "$0")"
export LC_ALL=C.UTF-8 TZ=UTC
python3 build.py
