// Retour de l'autorisation Google sur une adresse locale (ADR-0028) : le
// navigateur revient à `http://127.0.0.1:<port>/?code=…&state=…`, que seul ce
// téléphone peut atteindre. Le port se ferme dès le bon retour reçu.
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.sources

import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder

/** Ce que dit le navigateur au retour. */
data class RetourGoogle(val etat: String, val code: String?, val refus: String?) {
    companion object {
        /** Lit une adresse de retour, entière ou réduite à son chemin ; null si elle n'en est pas une. */
        fun lire(adresse: String): RetourGoogle? {
            val parametres = adresse.trim().substringBefore('#').substringAfter('?', "").split('&')
                .filter { '=' in it }
                .associate { decoder(it.substringBefore('=')) to decoder(it.substringAfter('=')) }
            val etat = parametres["state"]?.takeIf { it.isNotEmpty() } ?: return null
            val (code, refus) = parametres["code"] to parametres["error"]
            return if (code == null && refus == null) null else RetourGoogle(etat, code, refus)
        }

        private fun decoder(texte: String): String = try {
            URLDecoder.decode(texte, "UTF-8")
        } catch (_: IllegalArgumentException) {
            texte
        }
    }
}

class EcouteGoogle private constructor(private val prise: ServerSocket) : Closeable {
    val adresse: String = "http://127.0.0.1:${prise.localPort}"

    /**
     * Attend le retour que [reconnaitre] accepte ; null si l'écoute se ferme ou
     * expire avant. Une autre demande, d'où qu'elle vienne, ne l'arrête pas.
     */
    fun attendre(delai: Long = DELAI, reconnaitre: (RetourGoogle) -> Boolean): RetourGoogle? {
        val fin = System.nanoTime() + delai * 1_000_000
        while (true) {
            val reste = (fin - System.nanoTime()) / 1_000_000
            if (reste <= 0) return null
            try {
                prise.soTimeout = reste.toInt()
                prise.accept().use { visite -> servir(visite, reconnaitre)?.let { return it } }
            } catch (_: SocketTimeoutException) {
                // Visite muette, ou délai écoulé : le tour suivant le dira.
            } catch (_: IOException) {
                if (prise.isClosed) return null
            }
        }
    }

    private fun servir(visite: Socket, reconnaitre: (RetourGoogle) -> Boolean): RetourGoogle? {
        visite.soTimeout = DELAI_VISITE
        val demande = premiereLigne(visite).split(' ')
        val retour = demande.getOrNull(1)?.takeIf { demande.first() == "GET" }?.let(RetourGoogle::lire)
        val reconnu = retour != null && reconnaitre(retour)
        val page = if (reconnu) "Retour reçu. Vous pouvez fermer cette page et revenir à OmniContacts." else "Cette page ne sert qu'au retour de Google."
        val corps = "<!doctype html><html lang=\"fr\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>OmniContacts</title><p>$page</p></html>".toByteArray()
        val entete = "HTTP/1.1 ${if (reconnu) "200 OK" else "404 Not Found"}\r\nContent-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${corps.size}\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n"
        try {
            visite.getOutputStream().run {
                write(entete.toByteArray())
                write(corps)
                flush()
            }
        } catch (_: IOException) {
            // Navigateur déjà parti : le code reçu n'en vaut pas moins.
        }
        return retour.takeIf { reconnu }
    }

    /** Première ligne de la demande, bornée. */
    private fun premiereLigne(visite: Socket): String {
        val entree = visite.getInputStream()
        val ligne = StringBuilder()
        while (ligne.length < LIGNE_MAX) {
            val octet = entree.read()
            if (octet < 0 || octet == '\n'.code) break
            ligne.append(octet.toChar())
        }
        return ligne.toString().trimEnd()
    }

    override fun close() = prise.close()

    companion object {
        /** Temps laissé pour se connecter et accepter chez Google. */
        private const val DELAI = 10 * 60 * 1000L
        private const val DELAI_VISITE = 5000
        private const val LIGNE_MAX = 8192

        /** Ouvre un port libre, joignable de ce seul téléphone. */
        fun ouvrir(): EcouteGoogle = EcouteGoogle(ServerSocket(0, 4, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))))
    }
}
