package com.maxim2202.photostock

import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.ViewGroup
import android.webkit.DownloadListener
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        filePathCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else emptyArray())
        filePathCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )

        super.onCreate(savedInstanceState)

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val injectJs = """
                        (function() {
                          if (document.getElementById('psProfileTabBtn')) return;

                          const STORAGE_LOGO = 'photostock_profile_logo';
                          const STORAGE_NAME = 'photostock_profile_name';
                          const STORAGE_PREFIX = 'photostock_file_prefix';

                          const openBtn = document.createElement('button');
                          openBtn.id = 'psProfileTabBtn';
                          openBtn.type = 'button';
                          openBtn.textContent = 'Профіль';
                          openBtn.style.cssText = 'padding:6px 12px;border-radius:8px;border:1px solid #3b82f6;background:#1d4ed8;color:#fff;font-size:12px;font-weight:600;cursor:pointer;margin-left:8px;';

                          const headerLogo = document.createElement('img');
                          headerLogo.id = 'psHeaderLogo';
                          headerLogo.alt = 'Logo';
                          headerLogo.style.cssText = 'height:26px;width:26px;border-radius:6px;object-fit:contain;display:none;margin-left:8px;vertical-align:middle;background:#fff;padding:2px;';

                          const modal = document.createElement('div');
                          modal.id = 'psProfileModal';
                          modal.style.cssText = 'position:fixed;inset:0;background:rgba(0,0,0,0.75);display:none;align-items:center;justify-content:center;z-index:99999;padding:16px;';

                          modal.innerHTML = `
                            <div style="width:100%;max-width:380px;background:#111827;color:#f9fafb;border:1px solid #374151;border-radius:14px;padding:16px;font-family:sans-serif;box-sizing:border-box;">
                              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
                                <div style="font-size:16px;font-weight:700;">Профіль та логотип</div>
                                <button id="psCloseModalBtn" type="button" style="background:none;border:none;color:#9ca3af;font-size:20px;cursor:pointer;">✕</button>
                              </div>

                              <div style="display:flex;align-items:center;gap:12px;margin-bottom:14px;background:#1f2937;padding:10px;border-radius:10px;">
                                <img id="psModalLogoPreview" alt="Прев'ю логотипа" style="width:52px;height:52px;border-radius:8px;object-fit:contain;background:#fff;padding:4px;display:none;" />
                                <div style="flex:1;">
                                  <div id="psPreviewName" style="font-size:14px;font-weight:600;">Гість PhotoStock</div>
                                  <div id="psPreviewPrefix" style="font-size:12px;color:#9ca3af;">Префікс: photostock</div>
                                </div>
                              </div>

                              <label style="display:block;font-size:12px;color:#d1d5db;margin-bottom:4px;">Ім'я або назва бренду</label>
                              <input id="psNameInput" type="text" placeholder="Наприклад: Studio Max" style="width:100%;padding:8px 10px;border-radius:8px;border:1px solid #4b5563;background:#030712;color:#fff;margin-bottom:12px;box-sizing:border-box;" />

                              <label style="display:block;font-size:12px;color:#d1d5db;margin-bottom:4px;">Префікс для збережених файлів</label>
                              <input id="psPrefixInput" type="text" placeholder="photostock" style="width:100%;padding:8px 10px;border-radius:8px;border:1px solid #4b5563;background:#030712;color:#fff;margin-bottom:12px;box-sizing:border-box;" />

                              <input id="psLogoFileInput" type="file" accept="image/*" style="display:none;" />
                              <div style="display:flex;gap:8px;margin-bottom:12px;">
                                <button id="psChooseLogoBtn" type="button" style="flex:1;padding:8px 10px;border-radius:8px;border:1px solid #60a5fa;background:#2563eb;color:#fff;font-size:13px;cursor:pointer;">Обрати логотип</button>
                                <button id="psClearLogoBtn" type="button" style="padding:8px 10px;border-radius:8px;border:1px solid #ef4444;background:transparent;color:#fca5a5;font-size:13px;cursor:pointer;">Прибрати</button>
                              </div>

                              <button id="psSaveProfileBtn" type="button" style="width:100%;padding:10px;border-radius:8px;border:none;background:#16a34a;color:#fff;font-size:14px;font-weight:600;cursor:pointer;">Зберегти профіль</button>
                            </div>
                          `;

                          const header = document.querySelector('header') || document.body;
                          header.appendChild(headerLogo);
                          header.appendChild(openBtn);
                          document.body.appendChild(modal);

                          const closeBtn = document.getElementById('psCloseModalBtn');
                          const nameInput = document.getElementById('psNameInput');
                          const prefixInput = document.getElementById('psPrefixInput');
                          const fileInput = document.getElementById('psLogoFileInput');
                          const chooseLogoBtn = document.getElementById('psChooseLogoBtn');
                          const clearLogoBtn = document.getElementById('psClearLogoBtn');
                          const saveBtn = document.getElementById('psSaveProfileBtn');
                          const modalLogo = document.getElementById('psModalLogoPreview');
                          const previewName = document.getElementById('psPreviewName');
                          const previewPrefix = document.getElementById('psPreviewPrefix');

                          let tempLogo = localStorage.getItem(STORAGE_LOGO) || '';

                          function renderProfile() {
                            const savedName = localStorage.getItem(STORAGE_NAME) || 'Гість PhotoStock';
                            const savedPrefix = localStorage.getItem(STORAGE_PREFIX) || 'photostock';
                            nameInput.value = localStorage.getItem(STORAGE_NAME) || '';
                            prefixInput.value = savedPrefix;
                            previewName.textContent = savedName;
                            previewPrefix.textContent = 'Префікс: ' + savedPrefix;

                            if (tempLogo) {
                              modalLogo.src = tempLogo;
                              modalLogo.style.display = 'block';
                              headerLogo.src = tempLogo;
                              headerLogo.style.display = 'inline-block';
                            } else {
                              modalLogo.style.display = 'none';
                              headerLogo.style.display = 'none';
                            }
                          }

                          renderProfile();

                          openBtn.addEventListener('click', function() {
                            tempLogo = localStorage.getItem(STORAGE_LOGO) || '';
                            renderProfile();
                            modal.style.display = 'flex';
                          });

                          closeBtn.addEventListener('click', function() {
                            modal.style.display = 'none';
                          });

                          modal.addEventListener('click', function(e) {
                            if (e.target === modal) modal.style.display = 'none';
                          });

                          chooseLogoBtn.addEventListener('click', function() {
                            fileInput.click();
                          });

                          fileInput.addEventListener('change', function(e) {
                            const file = e.target.files && e.target.files[0];
                            if (!file) return;
                            const reader = new FileReader();
                            reader.onload = function() {
                              tempLogo = reader.result || '';
                              renderProfile();
                            };
                            reader.readAsDataURL(file);
                          });

                          clearLogoBtn.addEventListener('click', function() {
                            tempLogo = '';
                            renderProfile();
                          });

                          saveBtn.addEventListener('click', function() {
                            const cleanName = nameInput.value.trim();
                            const cleanPrefix = (prefixInput.value.trim() || 'photostock').replace(/[^a-zA-Z0-9_-]/g, '_');
                            try {
                              if (cleanName) {
                                localStorage.setItem(STORAGE_NAME, cleanName);
                              } else {
                                localStorage.removeItem(STORAGE_NAME);
                              }
                              localStorage.setItem(STORAGE_PREFIX, cleanPrefix);
                              if (tempLogo) {
                                localStorage.setItem(STORAGE_LOGO, tempLogo);
                              } else {
                                localStorage.removeItem(STORAGE_LOGO);
                              }
                            } catch (err) {}
                            renderProfile();
                            modal.style.display = 'none';
                          });
                        })();
                    """.trimIndent()
                    view?.evaluateJavascript(injectJs, null)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = filePathCallback
                    pickImageLauncher.launch("image/*")
                    return true
                }
            }

            setDownloadListener(DownloadListener { url, _, _, mimeType, _ ->
                try {
                    val uri = Uri.parse(url)
                    val extension = MimeTypeMap.getSingleton()
                        .getExtensionFromMimeType(mimeType)
                        ?: "jpg"
                    val fileName = "photostock_${System.currentTimeMillis()}.$extension"

                    val request = DownloadManager.Request(uri)
                    request.setMimeType(mimeType)
                    request.addRequestHeader("User-Agent", settings.userAgentString)
                    request.setTitle(fileName)
                    request.setDescription("Завантаження фото з PhotoStock")
                    request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

                    val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(this@MainActivity, "Завантаження розпочато", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Помилка завантаження: ${e.message}", Toast.LENGTH_LONG).show()
                }
            })
        }

        setContentView(webView)

        ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = bars.left
                topMargin = bars.top
                rightMargin = bars.right
                bottomMargin = bars.bottom
            }
            WindowInsetsCompat.CONSUMED
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        webView.loadUrl("file:///android_asset/index.html")
    }
}