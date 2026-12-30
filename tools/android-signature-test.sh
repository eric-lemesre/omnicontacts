#!/bin/sh
# Refus de la signature Android : pas de livraison sans clé, pas de clé
# remplacée, rien de laissé par une création manquée. Sans SDK ni appareil.
# [utest->req~version-signee-installable~1]
# POSIX sh strict.
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "${TMP}"' EXIT INT TERM
fail=0
export OMNICONTACTS_SIGNATURE="${TMP}/signature"

echo "android-signature-test — sans clé, aucune livraison"
if sh "${ROOT}/tools/android.sh" livraison >/dev/null 2>&1; then
    echo "ÉCHEC : livraison acceptée sans clé" >&2 ; fail=1
fi

echo "android-signature-test — une création manquée ne laisse pas de clé"
mkdir "${TMP}/bin"
printf '#!/bin/sh\nexit 1\n' > "${TMP}/bin/keytool"
chmod +x "${TMP}/bin/keytool"
if PATH="${TMP}/bin:${PATH}" sh "${ROOT}/tools/android.sh" cle >/dev/null 2>&1; then
    echo "ÉCHEC : création annoncée malgré l'échec de keytool" >&2 ; fail=1
fi
if [ -e "${OMNICONTACTS_SIGNATURE}" ]; then
    echo "ÉCHEC : une création manquée laisse un dossier de clé" >&2 ; fail=1
fi

echo "android-signature-test — une clé existante ne se remplace pas"
mkdir "${OMNICONTACTS_SIGNATURE}"
printf 'temoin\n' > "${OMNICONTACTS_SIGNATURE}/cle.p12"
if sh "${ROOT}/tools/android.sh" cle >/dev/null 2>&1; then
    echo "ÉCHEC : clé remplacée" >&2 ; fail=1
fi
if [ "$(cat "${OMNICONTACTS_SIGNATURE}/cle.p12")" != "temoin" ]; then
    echo "ÉCHEC : la clé en place a été touchée" >&2 ; fail=1
fi

if [ "${fail}" -ne 0 ]; then
    exit 1
fi
echo "android-signature-test : OK."
