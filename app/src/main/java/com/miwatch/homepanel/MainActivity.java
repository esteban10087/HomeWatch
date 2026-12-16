package com.miwatch.homepanel;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);

        String defaultUA = settings.getUserAgentString();
        settings.setUserAgentString(defaultUA.replace("; wv", ""));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new WatchBridge(), "WatchBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null && url.contains("home.google.com")) {
                    view.evaluateJavascript(WATCH_UI_JS, null);
                }
            }
        });

        webView.loadUrl("https://home.google.com");
    }

    public class WatchBridge {
        @JavascriptInterface
        public void vibrate() {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private static final String WATCH_UI_JS = """
        (function() {
            if (window.__watchHomeUI) return;
            window.__watchHomeUI = true;

            let watchMode = false;
            const ignored = [
                'menu', 'menú', 'buscar', 'search', 'cuenta', 'account',
                'ayuda', 'help', 'configuración', 'settings', 'cerrar', 'close',
                'google', 'favoritos', 'favorites', 'dispositivos', 'devices',
                'automatizaciones', 'automations', 'actividad', 'activity',
                'cámaras', 'cameras', 'wifi', 'inicio', 'home', 'añadir', 'add'
            ];

            const toggleBtn = document.createElement('button');
            toggleBtn.innerText = '⌚ Reloj';
            Object.assign(toggleBtn.style, {
                position: 'fixed',
                bottom: '10px',
                left: '50%',
                transform: 'translateX(-50%)',
                zIndex: '2147483647',
                background: '#1a73e8',
                color: '#ffffff',
                border: 'none',
                borderRadius: '20px',
                padding: '6px 14px',
                fontSize: '12px',
                fontWeight: 'bold',
                boxShadow: '0 2px 10px rgba(0,0,0,0.8)',
                cursor: 'pointer'
            });
            document.body.appendChild(toggleBtn);

            const overlay = document.createElement('div');
            Object.assign(overlay.style, {
                position: 'fixed',
                top: '0',
                left: '0',
                width: '100vw',
                height: '100vh',
                background: '#000000',
                zIndex: '2147483646',
                display: 'none',
                flexDirection: 'column',
                fontFamily: 'sans-serif',
                color: '#ffffff'
            });
            document.body.appendChild(overlay);

            function findDevices(root, results) {
                const nodes = root.querySelectorAll('button, [role="button"], [role="switch"]');
                for (const el of nodes) {
                    if (el === toggleBtn || overlay.contains(el)) continue;
                    const rect = el.getBoundingClientRect();
                    if (rect.width < 45 || rect.height < 40) continue;

                    const rawText = (el.innerText || el.getAttribute('aria-label') || '').trim();
                    if (rawText.length < 2 || rawText.length > 55) continue;

                    const lower = rawText.toLowerCase();
                    if (ignored.some(word => lower === word)) continue;

                    results.push({ el: el, text: rawText });
                }
                const all = root.querySelectorAll('*');
                for (const node of all) {
                    if (node.shadowRoot) findDevices(node.shadowRoot, results);
                }
                return results;
            }

            function renderCarousel() {
                overlay.innerHTML = '';
                const devices = findDevices(document, []);

                const topBar = document.createElement('div');
                Object.assign(topBar.style, {
                    position: 'absolute',
                    top: '8px',
                    width: '100%',
                    display: 'flex',
                    justifyContent: 'center',
                    alignItems: 'center',
                    gap: '10px',
                    zIndex: '10',
                    fontSize: '12px',
                    color: '#aaaaaa'
                });

                const refreshBtn = document.createElement('button');
                refreshBtn.innerText = '↻ Actualizar';
                Object.assign(refreshBtn.style, {
                    background: '#1c1c1e',
                    color: '#ffffff',
                    border: '1px solid #333',
                    borderRadius: '14px',
                    padding: '4px 10px',
                    fontSize: '11px'
                });
                refreshBtn.onclick = () => {
                    if (window.WatchBridge) window.WatchBridge.vibrate();
                    renderCarousel();
                };
                topBar.appendChild(refreshBtn);
                overlay.appendChild(topBar);

                if (devices.length === 0) {
                    const empty = document.createElement('div');
                    empty.innerText = 'No se detectaron dispositivos.\\nCambia a "🌐 Web" para entrar a Dispositivos o iniciar sesión.';
                    Object.assign(empty.style, {
                        margin: 'auto',
                        padding: '28px',
                        textAlign: 'center',
                        fontSize: '14px',
                        color: '#bbbbbb'
                    });
                    overlay.appendChild(empty);
                    return;
                }

                const track = document.createElement('div');
                Object.assign(track.style, {
                    display: 'flex',
                    flexDirection: 'row',
                    overflowX: 'auto',
                    scrollSnapType: 'x mandatory',
                    width: '100vw',
                    height: '100vh',
                    WebkitOverflowScrolling: 'touch'
                });

                devices.forEach((item, index) => {
                    const slide = document.createElement('div');
                    Object.assign(slide.style, {
                        flex: '0 0 100vw',
                        height: '100vh',
                        scrollSnapAlign: 'center',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        boxSizing: 'border-box',
                        padding: '20px'
                    });

                    const textLower = item.text.toLowerCase();
                    const isOn = textLower.includes('encendid') ||
                                 textLower.includes('activad') ||
                                 textLower.includes(' on') ||
                                 item.el.getAttribute('aria-pressed') === 'true' ||
                                 item.el.getAttribute('aria-checked') === 'true';

                    const bigBtn = document.createElement('button');
                    const lines = item.text.split(String.fromCharCode(10)).filter(Boolean);
                    const title = lines[0] || item.text;
                    const status = lines.slice(1).join(' ');

                    bigBtn.innerHTML =
                        '<div style="font-size:16px;font-weight:bold;line-height:1.2;margin-bottom:6px;">' + title + '</div>' +
                        (status ? '<div style="font-size:12px;opacity:0.85;">' + status + '</div>' : '') +
                        '<div style="font-size:10px;opacity:0.5;margin-top:8px;">' + (index + 1) + ' / ' + devices.length + '</div>';

                    Object.assign(bigBtn.style, {
                        width: '64vmin',
                        height: '64vmin',
                        borderRadius: '50%',
                        border: isOn ? '3px solid #8ab4f8' : '2px solid #444444',
                        background: isOn ? '#1e3a5f' : '#161618',
                        color: '#ffffff',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        textAlign: 'center',
                        padding: '14px',
                        boxSizing: 'border-box',
                        transition: 'transform 0.1s'
                    });

                    bigBtn.onclick = () => {
                        if (window.WatchBridge) window.WatchBridge.vibrate();
                        bigBtn.style.transform = 'scale(0.92)';
                        item.el.click();
                        setTimeout(() => {
                            const scrollPos = track.scrollLeft;
                            renderCarousel();
                            const newTrack = overlay.querySelector('div[style*="scroll-snap-type"]');
                            if (newTrack) newTrack.scrollLeft = scrollPos;
                        }, 900);
                    };

                    slide.appendChild(bigBtn);
                    track.appendChild(slide);
                });

                overlay.appendChild(track);
            }

            toggleBtn.onclick = () => {
                if (window.WatchBridge) window.WatchBridge.vibrate();
                watchMode = !watchMode;
                if (watchMode) {
                    renderCarousel();
                    overlay.style.display = 'flex';
                    toggleBtn.innerText = '🌐 Web';
                    toggleBtn.style.background = '#333333';
                } else {
                    overlay.style.display = 'none';
                    toggleBtn.innerText = '⌚ Reloj';
                    toggleBtn.style.background = '#1a73e8';
                }
            };
        })();
    """;
}
