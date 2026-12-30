#!/bin/sh
# Construction de l'application Android (ADR-0009).
# [impl->req~compte-systeme-dedie~1]
#
#   sh tools/android.sh natif      # bibliothèque Rust (cargo-ndk) + liaisons Kotlin (UniFFI)
#   sh tools/android.sh verifier   # natif, puis lint, tests JVM et APK de débogage (porte CI)
#   sh tools/android.sh cle        # crée la clé de signature, une seule fois (ADR-0031)
#   sh tools/android.sh livraison  # APK signé, vérifié, dans build/livraison (ADR-0031)
#
# La bibliothèque native se construit pour arm64-v8a (le Fairphone) et
# x86_64 (l'émulateur), en release, dans android/app/build/rust/jniLibs ;
# les liaisons Kotlin, générées par le uniffi-bindgen du workspace (même
# version qu'UniFFI dans la bibliothèque), dans
# android/app/build/generated/uniffi. Rien n'est versionné de ce qui est
# produit ici (R8). Gradle appelle « natif » avant chaque construction.
#
# Prérequis (tools/bootstrap.d/70-android.sh) : SDK Android (ANDROID_HOME ou
# android/local.properties) avec la plateforme 37.2 et le NDK épinglé, cibles
# Rust Android (rust-toolchain.toml), cargo-ndk.
#
# POSIX sh strict.
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "${ROOT}"

ABIS="arm64-v8a x86_64"
# NDK épinglé (ADR-0009) : installé dans le SDK par
# « sdkmanager "ndk;${NDK_VERSION}" ».
NDK_VERSION="28.2.13676358"
MIN_SDK=33
JNI="${ROOT}/android/app/build/rust/jniLibs"
LIAISONS="${ROOT}/android/app/build/generated/uniffi"

sdk() {
    if [ -n "${ANDROID_HOME:-}" ]; then
        printf '%s' "${ANDROID_HOME}"
    elif [ -f "${ROOT}/android/local.properties" ]; then
        sed -n 's/^sdk\.dir=//p' "${ROOT}/android/local.properties"
    fi
}

ndk() {
    _sdk="$(sdk)"
    [ -n "${_sdk}" ] || return 1
    printf '%s' "${_sdk}/ndk/${NDK_VERSION}"
}

natif() {
    _ndk="$(ndk)" || true
    if [ -z "${_ndk}" ] || [ ! -d "${_ndk}" ]; then
        echo "ÉCHEC : NDK ${NDK_VERSION} introuvable dans le SDK (ANDROID_HOME ou android/local.properties ; sdkmanager \"ndk;${NDK_VERSION}\")" >&2
        return 1
    fi
    if ! command -v cargo-ndk >/dev/null 2>&1; then
        echo "ÉCHEC : cargo-ndk absent (sh tools/bootstrap.sh --verifie)" >&2
        return 1
    fi
    _cibles=""
    for _abi in ${ABIS}; do
        _cibles="${_cibles} -t ${_abi}"
    done
    # shellcheck disable=SC2086 — découpage voulu des options de cible.
    ANDROID_NDK_HOME="${_ndk}" CARGO_INCREMENTAL=0 cargo ndk ${_cibles} \
        --platform "${MIN_SDK}" -o "${JNI}" build --locked --release -p omnicontacts-ffi

    # Liaisons générées depuis la bibliothèque arm64 : ses métadonnées
    # UniFFI sont celles de toutes les cibles.
    _lib="${JNI}/arm64-v8a/libomnicontacts_ffi.so"
    rm -rf "${LIAISONS}"
    CARGO_INCREMENTAL=0 cargo run --locked --quiet -p omnicontacts-ffi --bin uniffi-bindgen -- \
        generate --library "${_lib}" --language kotlin --no-format --out-dir "${LIAISONS}"
}

verifier() {
    natif
    cd "${ROOT}/android"
    ./gradlew --no-daemon --quiet lintDebug testDebugUnitTest assembleDebug
}

# [impl->req~version-signee-installable~1]
# La clé et son mot de passe vivent hors du dépôt, dans SIGNATURE.
SIGNATURE="${OMNICONTACTS_SIGNATURE:-${HOME}/.config/omnicontacts/signature}"
DEBOGAGE="${OMNICONTACTS_CLE_DEBOGAGE:-${HOME}/.android/debug.keystore}"

apksigner() {
    _outil="$(find "$(sdk)/build-tools" -name apksigner -type f 2>/dev/null | sort | tail -n 1)"
    if [ -z "${_outil}" ]; then
        echo "ÉCHEC : apksigner introuvable dans le SDK (sdkmanager \"build-tools;37.0.0\")" >&2
        return 1
    fi
    "${_outil}" "$@"
}

creer_cle() {
    head -c 32 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$1/mot-de-passe" || return 1
    keytool -genkeypair -storetype PKCS12 -keystore "$1/cle.p12" -alias omnicontacts \
        -keyalg RSA -keysize 4096 -validity 18250 -dname "CN=OmniContacts" \
        -storepass:file "$1/mot-de-passe" >/dev/null 2>&1 || return 1
    # La lignée fait accepter la clé neuve sur un téléphone qui a la version de
    # débogage, sans rien effacer ; l'ancienne n'y garde aucun autre droit.
    if [ -f "${DEBOGAGE}" ]; then
        apksigner rotate --out "$1/lignee" \
            --old-signer --ks "${DEBOGAGE}" --ks-pass pass:android \
            --set-installed-data true --set-shared-uid false --set-permission false \
            --set-rollback false --set-auth false \
            --new-signer --ks "$1/cle.p12" --ks-pass "file:$1/mot-de-passe" || return 1
    fi
}

cle() {
    if [ -e "${SIGNATURE}" ]; then
        echo "ÉCHEC : une clé existe déjà dans ${SIGNATURE} ; la remplacer empêcherait toute mise à jour" >&2
        return 1
    fi
    umask 077
    mkdir -p "$(dirname "${SIGNATURE}")"
    # Dans un dossier à part, renommé une fois complet : une création manquée
    # ne laisse pas de clé à moitié faite.
    _neuf="$(mktemp -d "${SIGNATURE}.XXXXXX")"
    if ! creer_cle "${_neuf}"; then
        rm -rf "${_neuf}"
        echo "ÉCHEC : clé non créée" >&2
        return 1
    fi
    mv "${_neuf}" "${SIGNATURE}"
    echo "Clé créée dans ${SIGNATURE}. Copiez ce dossier en lieu sûr : perdue, plus aucune mise à jour n'est possible."
}

livraison() {
    if [ ! -f "${SIGNATURE}/cle.p12" ] || [ ! -f "${SIGNATURE}/mot-de-passe" ]; then
        echo "ÉCHEC : aucune clé dans ${SIGNATURE} (sh tools/android.sh cle)" >&2
        return 1
    fi
    natif
    (cd "${ROOT}/android" && ./gradlew --no-daemon --quiet assembleRelease)
    _version="$(cat "${ROOT}/VERSION")"
    _sortie="${ROOT}/build/livraison"
    _apk="${_sortie}/omnicontacts-${_version}.apk"
    mkdir -p "${_sortie}"
    signer "${ROOT}/android/app/build/outputs/apk/release/app-release-unsigned.apk" "${_apk}"
    (cd "${_sortie}" && sha256sum "omnicontacts-${_version}.apk" > "omnicontacts-${_version}.apk.sha256")
    echo "APK signé : ${_apk}"
}

# signer <apk non signé> <apk signé> : signe, puis refuse un résultat qui ne se
# vérifie pas, ou qu'un ordinateur pourrait déboguer.
signer() {
    set -- "$1" "$2" --ks "${SIGNATURE}/cle.p12" --ks-pass "file:${SIGNATURE}/mot-de-passe"
    _source="$1"
    _cible="$2"
    shift 2
    if [ -f "${SIGNATURE}/lignee" ]; then
        set -- "$@" --lineage "${SIGNATURE}/lignee" --rotation-min-sdk-version 28
    fi
    rm -f "${_cible}"
    # Android 13 au moins : la signature v3 suffit.
    apksigner sign "$@" --v1-signing-enabled false --v2-signing-enabled false \
        --v4-signing-enabled false --out "${_cible}" "${_source}"
    apksigner verify --min-sdk-version "${MIN_SDK}" "${_cible}"
    _aapt="$(find "$(sdk)/build-tools" -name aapt2 -type f | sort | tail -n 1)"
    if "${_aapt}" dump badging "${_cible}" | grep -q '^application-debuggable'; then
        rm -f "${_cible}"
        echo "ÉCHEC : version de débogage, refusée à la livraison" >&2
        return 1
    fi
}

case "${1:-}" in
    natif) natif ;;
    verifier) verifier ;;
    cle) cle ;;
    livraison) livraison ;;
    signer) signer "${2:?apk}" "${3:?sortie}" ;;
    *)
        echo "usage : sh tools/android.sh natif|verifier|cle|livraison" >&2
        exit 2
        ;;
esac
