package com.philco.dynbar;

import android.content.Context;

import java.io.InputStream;
import java.io.IOException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

import org.conscrypt.Conscrypt;

/**
 * Fábrica TLS 1.2 para o KitKat via Conscrypt (cifras/curvas modernas que o
 * OpenSSL da plataforma não oferece — o endpoint Open-Meteo/Cloudflare rejeita
 * o ClientHomework do Android 4.4). Verificação de certificado PRESERVADA:
 * trust do sistema + roots pinados (ISRG X1, DigiCert G2) que faltam na store
 * de 2013 do KitKat. Sem setEnabledProtocols forçado: os sockets do Conscrypt
 * já negociam TLSv1.2 (forçar protocolos no wrapper deu "No enabled protocols"
 * no device).
 */
public final class Tls12SocketFactory {

    private static volatile SSLSocketFactory cached;

    public static SSLSocketFactory create(Context context) throws Exception {
        SSLSocketFactory current = cached;
        if (current != null) return current;
        synchronized (Tls12SocketFactory.class) {
            if (cached == null) {
                SSLContext sslContext = SSLContext.getInstance("TLSv1.2", Conscrypt.newProvider());
                sslContext.init(null, new TrustManager[]{pinnedTrustManager(context.getApplicationContext())}, null);
                cached = sslContext.getSocketFactory();
            }
            return cached;
        }
    }

    private static X509TrustManager pinnedTrustManager(Context context) throws Exception {
        TrustManagerFactory systemFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        systemFactory.init((KeyStore) null);
        final X509TrustManager system = findX509(systemFactory.getTrustManagers());

        KeyStore bundled = KeyStore.getInstance(KeyStore.getDefaultType());
        bundled.load(null, null);
        int[] rawIds = {R.raw.isrg_root_x1, R.raw.digicert_global_root_g2};
        for (int rawId : rawIds) {
            InputStream input = null;
            try {
                input = context.getResources().openRawResource(rawId);
                Certificate root = CertificateFactory.getInstance("X.509").generateCertificate(input);
                bundled.setCertificateEntry("root-" + rawId, root);
            } finally {
                if (input != null) try { input.close(); } catch (IOException ignored) { }
            }
        }
        TrustManagerFactory pinnedFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        pinnedFactory.init(bundled);
        final X509TrustManager pinned = findX509(pinnedFactory.getTrustManagers());
        return new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                system.checkClientTrusted(chain, authType);
            }
            @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                try {
                    system.checkServerTrusted(chain, authType);
                } catch (CertificateException oldStoreFailure) {
                    try {
                        pinned.checkServerTrusted(chain, authType);
                    } catch (CertificateException untrusted) {
                        throw new CertificateException("Chain not trusted by system or pinned roots", untrusted);
                    }
                }
            }
            @Override public X509Certificate[] getAcceptedIssuers() {
                List<X509Certificate> all = new ArrayList<X509Certificate>();
                for (X509Certificate c : system.getAcceptedIssuers()) all.add(c);
                for (X509Certificate c : pinned.getAcceptedIssuers()) all.add(c);
                return all.toArray(new X509Certificate[0]);
            }
        };
    }

    private static X509TrustManager findX509(TrustManager[] managers) throws CertificateException {
        for (TrustManager manager : managers) {
            if (manager instanceof X509TrustManager) return (X509TrustManager) manager;
        }
        throw new CertificateException("No X.509 trust manager available");
    }

    private Tls12SocketFactory() { }
}