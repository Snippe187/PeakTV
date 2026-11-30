package de.peaktv.launcher

import android.content.Context
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory

/**
 * Android 4.4 cannot negotiate the encryption GitHub and others require, so HTTPS runs through Conscrypt
 * (Google's TLS library). The box's certificate list is also too old: PeakTV checks against the system's
 * list plus a few current public roots in res/raw. Only PeakTV uses them; Android itself is unchanged.
 */
object Net {
    private val extraRoots = intArrayOf(
        R.raw.root_sectigo_e46, R.raw.root_sectigo_r46, R.raw.root_usertrust_ecc, R.raw.root_usertrust_rsa,
        R.raw.root_isrg_x1, R.raw.root_isrg_x2, R.raw.root_digicert_g2
    )
    private var factory: SSLSocketFactory? = null

    @Synchronized
    private fun factory(c: Context): SSLSocketFactory = factory ?: run {
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
        val system = KeyStore.getInstance("AndroidCAStore").apply { load(null, null) }
        for (a in system.aliases()) store.setCertificateEntry(a, system.getCertificate(a))
        val x509 = CertificateFactory.getInstance("X.509")
        for (id in extraRoots) c.resources.openRawResource(id).use { store.setCertificateEntry("peaktv$id", x509.generateCertificate(it)) }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(store) }
        val ssl = SSLContext.getInstance("TLS", org.conscrypt.Conscrypt.newProvider())
        ssl.init(null, trust.trustManagers, null)
        ssl.socketFactory.also { factory = it }
    }

    /** [context] is only needed for https addresses. */
    fun open(url: String, context: Context? = null): java.net.HttpURLConnection {
        val c = URL(url).openConnection() as java.net.HttpURLConnection
        if (c is HttpsURLConnection && context != null) c.sslSocketFactory = factory(context.applicationContext)
        c.connectTimeout = 8000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "PeakTV")
        return c
    }

    fun get(url: String, context: Context? = null): String = open(url, context).inputStream.bufferedReader().use { it.readText() }
}
