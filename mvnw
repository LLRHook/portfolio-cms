#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

# ----------------------------------------------------------------------------
# Apache Maven Wrapper startup batch script, version 3.2.0
# ----------------------------------------------------------------------------

set -euf
[ "${MVNW_VERBOSE-}" != true ] || set -x

# OS specific support
case "$(uname -s)" in
CYGWIN* | MINGW* | MSYS*) cygwin=true ;;
*) cygwin=false ;;
esac

# Resolve script source directory
MAVEN_PROJECTBASEDIR="${MAVEN_BASEDIR:-$(cd "$(dirname "$0")" && pwd)}"
MAVEN_USER_HOME="${MAVEN_USER_HOME:-${HOME}/.m2}"

distributionUrl="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.6/apache-maven-3.9.6-bin.zip"
[ -z "${MVNW_REPOURL-}" ] || distributionUrl="${MVNW_REPOURL}/org/apache/maven/apache-maven/3.9.6/apache-maven-3.9.6-bin.zip"
distributionUrlName="${distributionUrl##*/}"
distributionUrlNameMain="${distributionUrlName%.*}"
MAVEN_HOME="${MAVEN_USER_HOME}/wrapper/dists/${distributionUrlNameMain}"

exec_maven() {
  unset MVNW_VERBOSE MVNW_USERNAME MVNW_PASSWORD MVNW_REPOURL || :
  exec "$MAVEN_HOME/bin/mvn" "$@" || die "cannot exec maven"
}

if [ -d "$MAVEN_HOME" ]; then
  exec_maven "$@"
fi

die() {
  echo "$1" >&2
  exit 1
}

verbose() { :; }
[ "${MVNW_VERBOSE-}" != true ] || verbose() { echo "$1"; }

download() {
  local url="$1" dest="$2" tmpfile
  tmpfile="$(mktemp)" || die "cannot create temp file"
  verbose "Downloading $url to $tmpfile"
  if command -v curl >/dev/null 2>&1; then
    curl ${MVNW_USERNAME:+-u "$MVNW_USERNAME:$MVNW_PASSWORD"} -fsSL -o "$tmpfile" "$url" || die "curl failed"
  elif command -v wget >/dev/null 2>&1; then
    wget ${MVNW_USERNAME:+--user="$MVNW_USERNAME" --password="$MVNW_PASSWORD"} -q -O "$tmpfile" "$url" || die "wget failed"
  else
    die "no curl or wget"
  fi
  mv "$tmpfile" "$dest"
}

mkdir -p "$MAVEN_USER_HOME/wrapper/dists" "$MAVEN_USER_HOME/wrapper/tmp"
tmpZip="$MAVEN_USER_HOME/wrapper/tmp/$distributionUrlName"

verbose "Downloading $distributionUrl"
download "$distributionUrl" "$tmpZip"

verbose "Unzipping $tmpZip to $MAVEN_HOME"
unzip -q "$tmpZip" -d "$MAVEN_HOME-tmp" || die "unzip failed"
mv "$MAVEN_HOME-tmp/$distributionUrlNameMain" "$MAVEN_HOME" || die "cannot move maven"
rm -rf "$MAVEN_HOME-tmp"

exec_maven "$@"
