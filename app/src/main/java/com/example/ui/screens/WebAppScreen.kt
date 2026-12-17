package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.provider.ContactsContract
import android.provider.MediaStore
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import java.security.MessageDigest
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.OrbitronFamily
import org.json.JSONObject
import java.io.File

private const val DEFAULT_WEB_APP_URL = "https://asi-shop.vercel.app/index.html"

private val WEBVIEW_NATIVE_BRIDGE_JS = """
(function() {
  if (!window.__stContactBridgeReady) {
    window.__stContactBridgeReady = true;
    window.__stContactResolvers = {};
    window.__stOnContactPicked = function(reqId, name, phone) {
      var cb = window.__stContactResolvers[reqId];
      if (!cb) return;
      delete window.__stContactResolvers[reqId];
      if (name || phone) {
        cb.resolve([{ name: name ? [name] : [], tel: phone ? [phone] : [] }]);
      } else {
        cb.resolve([]);
      }
    };
    try {
      Object.defineProperty(navigator, 'contacts', {
        configurable: true,
        value: {
          getProperties: async function() { return ['name', 'tel']; },
          select: function(props, opts) {
            return new Promise(function(resolve, reject) {
              if (!window.AndroidContactBridge) {
                reject(new Error('Contact bridge unavailable'));
                return;
              }
              var reqId = 'c_' + Date.now() + '_' + Math.random().toString(36).slice(2);
              window.__stContactResolvers[reqId] = { resolve: resolve, reject: reject };
              window.AndroidContactBridge.openContactPicker(reqId);
            });
          }
        }
      });
    } catch (e) {}
  }

  if (!window.__stCameraPatched && navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
    window.__stCameraPatched = true;
    var origGUM = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
    navigator.mediaDevices.getUserMedia = async function(constraints) {
      var next = constraints;
      try {
        if (constraints && typeof constraints.video === 'object' && constraints.video !== null) {
          var vCopy = Object.assign({}, constraints.video);
          if (vCopy.width && vCopy.width.ideal === 1280 && vCopy.height && vCopy.height.ideal === 960) {
            vCopy.width = { ideal: 1920 };
            vCopy.height = { ideal: 1080 };
          }
          next = Object.assign({}, constraints, { video: vCopy });
        }
      } catch (e) {}

      var stream;
      try {
        stream = await origGUM(next);
      } catch (e1) {
        stream = await origGUM(constraints);
      }

      try {
        stream.getVideoTracks().forEach(function(track) {
          if (typeof track.getCapabilities === 'function' && typeof track.applyConstraints === 'function') {
            var caps = track.getCapabilities() || {};
            var adv = {};
            if (caps.zoom && typeof caps.zoom.min === 'number' && typeof caps.zoom.max === 'number') {
              if (caps.zoom.min <= 1.0 && caps.zoom.max >= 1.0) {
                adv.zoom = 1.0;
              } else {
                adv.zoom = caps.zoom.min;
              }
            }
            if (Array.isArray(caps.focusMode) && caps.focusMode.indexOf('continuous') !== -1) {
              adv.focusMode = 'continuous';
            }
            if (Object.keys(adv).length > 0) {
              track.applyConstraints({ advanced: [adv] }).catch(function() {});
            }
          }
        });
      } catch (e2) {}

      return stream;
    };

    var camVideoEl = document.getElementById('camVideo');
    if (camVideoEl && !camVideoEl.__stFocusBound) {
      camVideoEl.__stFocusBound = true;
      camVideoEl.style.objectFit = 'contain';
      camVideoEl.addEventListener('click', function() {
        try {
          var s = camVideoEl.srcObject;
          if (!s) return;
          s.getVideoTracks().forEach(function(track) {
            if (typeof track.getCapabilities === 'function' && typeof track.applyConstraints === 'function') {
              var caps = track.getCapabilities() || {};
              if (Array.isArray(caps.focusMode)) {
                var mode = caps.focusMode.indexOf('single-shot') !== -1 ? 'single-shot' :
                           (caps.focusMode.indexOf('continuous') !== -1 ? 'continuous' : null);
                if (mode) track.applyConstraints({ advanced: [{ focusMode: mode }] }).catch(function() {});
              }
            }
          });
        } catch (e) {}
      });
    }
  }

  // 1) WebView touch-action & overscroll CSS so horizontal swipes never get stolen by WebView overscroll
  if (!document.getElementById('stWebViewSwipeStyle')) {
    var st = document.createElement('style');
    st.id = 'stWebViewSwipeStyle';
    st.textContent = [
      'html, body, #mainAppShell { overscroll-behavior-x: none !important; }',
      '#mainAppShell main, #mainAppShell main > *, .cloud-card, .form-card, .record-card, .kpi-grid { touch-action: pan-y; }',
      '#mainNavTabBar, .tab-bar, .filter-chips, .settings-sub-bar, .stk-cat-nav, .rq-cat-pills, .swipe-wrap { touch-action: pan-x pan-y !important; }',
      '.st-wv-swipe-btn.on { background: rgba(52,199,89,0.18) !important; color: #34c759 !important; border-color: rgba(52,199,89,0.6) !important; }',
      '.st-quick-swipe-row { display:flex; align-items:center; justify-content:space-between; gap:10px; margin-top:10px; padding-top:10px; border-top:1px solid var(--border-line); }',
      '.st-quick-swipe-pill { padding: 8px 14px; border-radius: 999px; font-size: 12px; font-weight: 800; border: 1px solid var(--border-line); background: var(--input-bg); color: var(--text-sub); cursor: pointer; }',
      '.st-quick-swipe-pill.on { background: #34c759; color: #000; border-color: #34c759; }'
    ].join('\n');
    (document.head || document.documentElement).appendChild(st);
  }

  // 2) Settings Sliding Swipe ON/OFF button inside Settings (#paneSettings)
  function isSwipeOn() {
    try {
      if (typeof isUiSwipeSlideEnabled === 'function') return !!isUiSwipeSlideEnabled();
      var v = localStorage.getItem('st_ui_swipe_slide_v1');
      return v === null ? true : v === '1';
    } catch (e) { return true; }
  }

  function toggleSwipeFromSettings() {
    var next = !isSwipeOn();
    if (typeof saveUiSwipeSlideSetting === 'function') {
      saveUiSwipeSlideSetting(next);
    } else {
      try { localStorage.setItem('st_ui_swipe_slide_v1', next ? '1' : '0'); } catch (e) {}
      var chk = document.getElementById('chkUiSwipeSlide');
      if (chk) chk.checked = next;
    }
    syncSettingsSwipeButtons();
  }

  function syncSettingsSwipeButtons() {
    var on = isSwipeOn();
    var subBtn = document.getElementById('setNumSwipeBtn');
    if (subBtn) {
      subBtn.classList.toggle('on', on);
      subBtn.textContent = '13. 👆 Swipe ' + (on ? 'On' : 'Off');
    }
    var quickBtn = document.getElementById('btnSettingsQuickSwipeToggle');
    if (quickBtn) {
      quickBtn.classList.toggle('on', on);
      quickBtn.textContent = on ? '👆 Swipe: ON' : '🚫 Swipe: OFF';
    }
  }

  function ensureSettingsSwipeControls() {
    var bar = document.querySelector('#paneSettings .settings-sub-bar');
    if (bar && !document.getElementById('setNumSwipeBtn')) {
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.id = 'setNumSwipeBtn';
      btn.className = 'settings-sub-btn settings-sub-num st-wv-swipe-btn';
      btn.onclick = toggleSwipeFromSettings;
      var hideBtn = document.getElementById('setNumHideBtn');
      if (hideBtn && hideBtn.nextSibling) {
        bar.insertBefore(btn, hideBtn.nextSibling);
      } else {
        bar.appendChild(btn);
      }
    }
    var quickCard = document.querySelector('#paneSettings .settings-quick-card');
    if (quickCard && !document.getElementById('stQuickSwipeRow')) {
      var row = document.createElement('div');
      row.id = 'stQuickSwipeRow';
      row.className = 'st-quick-swipe-row';
      row.innerHTML = '<div><div style="font-weight:800; font-size:12.5px;">👆 Sliding Swipe Switch</div><div style="font-size:11px; color:var(--text-sub);">Left / Right slide se pages switch karein</div></div>';
      var pill = document.createElement('button');
      pill.type = 'button';
      pill.id = 'btnSettingsQuickSwipeToggle';
      pill.className = 'st-quick-swipe-pill';
      pill.onclick = toggleSwipeFromSettings;
      row.appendChild(pill);
      quickCard.appendChild(row);
    }
    syncSettingsSwipeButtons();
  }

  if (!window.__stSettingsSwipeTimer) {
    ensureSettingsSwipeControls();
    window.__stSettingsSwipeTimer = setInterval(ensureSettingsSwipeControls, 1000);
  } else {
    ensureSettingsSwipeControls();
  }

  // 3) Reliable WebView swipe fallback if Chromium cancels native touchend
  if (!window.__stSwipeFallbackReady) {
    window.__stSwipeFallbackReady = true;
    var SKIP_SEL = 'input,textarea,select,canvas,[contenteditable="true"],#mainNavTabBar,.tab-bar,.filter-chips,.settings-sub-bar,.sec-action-row,.stk-trigger-row,.kh-type-switch,#jPatternWrap,#tcPatternWrap,#jPatternPad,#tcPatternPad';

    function inHorizScroller(el) {
      for (var n = el; n && n !== document.body; n = n.parentElement) {
        if (n.scrollWidth > n.clientWidth + 4) {
          var ox = getComputedStyle(n).overflowX;
          if (ox === 'auto' || ox === 'scroll') return true;
        }
      }
      return false;
    }

    function swipeDisabledNow() {
      if (!isSwipeOn()) return true;
      var shell = document.getElementById('mainAppShell');
      if (!shell || shell.style.display === 'none') return true;
      return Array.from(document.querySelectorAll('.modal-curtain')).some(function(m) {
        return getComputedStyle(m).display !== 'none';
      });
    }

    function currentInnerSig() {
      var t = typeof activeTabId !== 'undefined' ? activeTabId : '';
      if (t === 'jobs' && typeof jobCatView !== 'undefined') return 'jobs:' + jobCatView;
      if (t === 'tc' && typeof tcCatView !== 'undefined') return 'tc:' + tcCatView;
      if (t === 'khata' && typeof currentKhataType !== 'undefined') return 'khata:' + currentKhataType;
      if (t === 'finance' && typeof financeSubTab !== 'undefined') return 'fin:' + financeSubTab;
      if (t === 'stock') return 'stock:' + (typeof stockStatusFilter !== 'undefined' ? stockStatusFilter : '') + ':' + (typeof activeStockOption !== 'undefined' ? activeStockOption : '');
      if (t === 'settings') {
        var act = document.querySelector('#paneSettings .settings-sub-btn.active');
        return 'set:' + (act ? act.id : '');
      }
      return t;
    }

    function triggerJelly(el, dir) {
      if (!el) return;
      var cls = dir > 0 ? 'nav-jelly-l' : 'nav-jelly-r';
      el.classList.remove('nav-jelly-l', 'nav-jelly-r');
      void el.offsetWidth;
      el.classList.add(cls);
      el.addEventListener('animationend', function() { el.classList.remove(cls); }, { once: true });
    }

    function fallbackNavigate(dir) {
      var tab = typeof activeTabId !== 'undefined' ? activeTabId : '';
      if (tab === 'jobs' && typeof setJobCatView === 'function') {
        var jItems = ['PICKUP', 'DELIVERY', 'DASHBOARD'];
        var ji = jItems.indexOf(typeof jobCatView !== 'undefined' ? jobCatView : 'PICKUP');
        if (ji !== -1 && jItems[ji + dir]) {
          setJobCatView(jItems[ji + dir], false);
          triggerJelly(document.getElementById('jobTicketsList'), dir);
          return true;
        }
      } else if (tab === 'tc' && typeof setJobCatView === 'function') {
        var tItems = ['SUBMIT', 'COLLECT'];
        var ti = tItems.indexOf(typeof tcCatView !== 'undefined' ? tcCatView : 'SUBMIT');
        if (ti !== -1 && tItems[ti + dir]) {
          setJobCatView(tItems[ti + dir], true);
          triggerJelly(document.getElementById('tcTicketsList'), dir);
          return true;
        }
      } else if (tab === 'khata' && typeof switchKhataType === 'function') {
        var kItems = ['CUSTOMER', 'SUPPLIER'];
        var ki = kItems.indexOf(typeof currentKhataType !== 'undefined' ? currentKhataType : 'CUSTOMER');
        if (ki !== -1 && kItems[ki + dir]) {
          switchKhataType(kItems[ki + dir]);
          triggerJelly(document.getElementById('khataPartiesList'), dir);
          return true;
        }
      } else if (tab === 'stock' && typeof stockCategoriesConfig !== 'undefined' && Array.isArray(stockCategoriesConfig)) {
        var stItems = stockCategoriesConfig.concat(['LOW_ALERT']);
        var stCur = (typeof stockStatusFilter !== 'undefined' && stockStatusFilter === 'LOW_ALERT')
          ? 'LOW_ALERT'
          : ((typeof activeStockOption !== 'undefined' && stItems.indexOf(activeStockOption) !== -1) ? activeStockOption : stItems[0]);
        var sti = stItems.indexOf(stCur);
        if (sti !== -1 && stItems[sti + dir]) {
          var nextSt = stItems[sti + dir];
          if (nextSt === 'LOW_ALERT') { stockStatusFilter = 'LOW_ALERT'; }
          else { stockStatusFilter = 'ALL'; activeStockOption = nextSt; }
          if (typeof renderStockCategoryUI === 'function') renderStockCategoryUI();
          if (typeof renderStockCards === 'function') renderStockCards();
          triggerJelly(document.getElementById('stockItemsList'), dir);
          return true;
        }
      } else if (tab === 'finance' && typeof switchFinanceSubTab === 'function') {
        var fItems = ['LOANS', 'INVESTMENTS', 'EXPENSES'];
        var fi = fItems.indexOf(typeof financeSubTab !== 'undefined' ? financeSubTab : 'LOANS');
        if (fi !== -1 && fItems[fi + dir]) {
          switchFinanceSubTab(fItems[fi + dir]);
          return true;
        }
      } else if (tab === 'settings' && typeof switchSettingsSubTab === 'function') {
        var sItems = ['backup', 'gdrive', 'recycle', 'display', 'theme', 'customize'];
        var actBtn = document.querySelector('#paneSettings .settings-sub-btn.active');
        var curSet = 'backup';
        if (actBtn && actBtn.id) {
          var m = /^setSub([A-Za-z]+)Btn$/.exec(actBtn.id);
          if (m && sItems.indexOf(m[1].toLowerCase()) !== -1) curSet = m[1].toLowerCase();
        }
        var si = sItems.indexOf(curSet);
        if (si !== -1 && sItems[si + dir]) { switchSettingsSubTab(sItems[si + dir]); return true; }
      }
      var order = Array.from(document.querySelectorAll('#mainNavTabBar [data-tab]')).map(function(b) {
        return b.getAttribute('data-tab');
      });
      var idx = order.indexOf(tab);
      if (idx !== -1 && order[idx + dir] && typeof switchTab === 'function') {
        var targetTab = order[idx + dir];
        switchTab(targetTab);
        var paneEl = document.getElementById('pane' + targetTab.charAt(0).toUpperCase() + targetTab.slice(1));
        triggerJelly(paneEl, dir);
        return true;
      }
      return false;
    }

    var pState = null;
    document.addEventListener('pointerdown', function(e) {
      if (e.pointerType !== 'touch' && e.pointerType !== 'pen') return;
      if (e.clientX < 20 || e.clientX > window.innerWidth - 20) return;
      var el = e.target instanceof Element ? e.target : null;
      if (!el || el.closest(SKIP_SEL) || inHorizScroller(el) || swipeDisabledNow()) return;
      pState = {
        id: e.pointerId,
        x: e.clientX,
        y: e.clientY,
        lastX: e.clientX,
        lastY: e.clientY,
        t: Date.now(),
        tab: typeof activeTabId !== 'undefined' ? activeTabId : '',
        sig: currentInnerSig()
      };
    }, true);

    document.addEventListener('pointermove', function(e) {
      if (!pState || e.pointerId !== pState.id) return;
      pState.lastX = e.clientX;
      pState.lastY = e.clientY;
    }, true);

    function finishPointer(e, isCancel) {
      if (!pState || e.pointerId !== pState.id) return;
      var st = pState;
      pState = null;
      var endX = (typeof e.clientX === 'number' && e.clientX !== 0) ? e.clientX : st.lastX;
      var endY = (typeof e.clientY === 'number' && e.clientY !== 0) ? e.clientY : st.lastY;
      var dx = endX - st.x;
      var dy = endY - st.y;
      var dt = Date.now() - st.t;
      if (Math.abs(dx) >= 42 && Math.abs(dx) > Math.abs(dy) * 1.3 && Math.abs(dy) <= 120 && dt <= 950) {
        var dir = dx < 0 ? 1 : -1;
        setTimeout(function() {
          var nowTab = typeof activeTabId !== 'undefined' ? activeTabId : '';
          var nowSig = currentInnerSig();
          if (nowTab === st.tab && nowSig === st.sig && !swipeDisabledNow()) {
            fallbackNavigate(dir);
          }
        }, isCancel ? 10 : 45);
      }
    }

    document.addEventListener('pointerup', function(e) { finishPointer(e, false); }, true);
    document.addEventListener('pointercancel', function(e) { finishPointer(e, true); }, true);
  }

  // 4) Manual File Backup & Download Bridge:
  // Android WebView exposes showDirectoryPicker but cannot open folder picker UI,
  // which blocks exportFullBackupFile() with a toast and stalls. Remove it so
  // exportFullBackupFile() uses the Android Downloads flow with exact .json filenames.
  if (!window.__stBackupHookReady) {
    window.__stBackupHookReady = true;
    try {
      Object.defineProperty(window, 'showDirectoryPicker', {
        value: undefined,
        configurable: true,
        writable: true
      });
    } catch (e) {
      try { window.showDirectoryPicker = undefined; } catch (e2) {}
    }

    var origAnchorClick = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function() {
      var self = this;
      var args = arguments;
      try {
        var dlName = self.getAttribute('download');
        var href = self.getAttribute('href') || self.href || '';
        if (dlName && window.AndroidDownloadBridge && (href.indexOf('blob:') === 0 || href.indexOf('data:') === 0)) {
          if (href.indexOf('data:') === 0) {
            window.AndroidDownloadBridge.saveBase64File(href, dlName, 'application/json');
            return;
          }
          if (href.indexOf('blob:') === 0) {
            fetch(href)
              .then(function(r) { return r.blob(); })
              .then(function(blob) {
                var reader = new FileReader();
                reader.onloadend = function() {
                  if (window.AndroidDownloadBridge && reader.result) {
                    window.AndroidDownloadBridge.saveBase64File(reader.result, dlName, blob.type || 'application/json');
                  }
                };
                reader.readAsDataURL(blob);
              })
              .catch(function() {
                origAnchorClick.apply(self, args);
              });
            return;
          }
        }
      } catch (e) {}
      return origAnchorClick.apply(self, args);
    };
  }

  // 5) Unlimited Native Overflow Storage for Android WebView (~5 MB localStorage fix):
  // Offloads heavy rolling snapshots (_snaps, st_pre_restore_backup, st_sync_base_) to
  // app-private files via AndroidStorageBridge and catches any remaining QuotaExceededError
  // so uploading QR background images, shop photos, clock backgrounds, and saving settings/data never fails.
  if (!window.__stStorageBridgeReady && window.AndroidStorageBridge) {
    window.__stStorageBridgeReady = true;
    try {
      var origGetItem = Storage.prototype.getItem;
      var origSetItem = Storage.prototype.setItem;
      var origRemoveItem = Storage.prototype.removeItem;
      var origClear = Storage.prototype.clear;

      function isBloatKey(k) {
        if (!k) return false;
        return /_snaps$|st_pre_restore_backup|st_sync_base_/i.test(k);
      }

      function isSecondaryLargeKey(k) {
        if (!k) return false;
        return isBloatKey(k) || /st_ai_chat_history|st_activity_log/i.test(k);
      }

      function sweepBloatToNative(ls) {
        var moved = 0;
        try {
          var keys = [];
          for (var i = 0; i < ls.length; i++) {
            var k = ls.key(i);
            if (k && isSecondaryLargeKey(k)) keys.push(k);
          }
          for (var j = 0; j < keys.length; j++) {
            var key = keys[j];
            var v = origGetItem.call(ls, key);
            if (v !== null && v !== undefined) {
              if (window.AndroidStorageBridge.setItem(key, String(v))) {
                origRemoveItem.call(ls, key);
                moved++;
              }
            }
          }
        } catch (e) {}
        return moved;
      }

      Storage.prototype.getItem = function(key) {
        var val = origGetItem.call(this, key);
        if (val === null && this === window.localStorage && key) {
          try {
            if (window.AndroidStorageBridge.hasKey(String(key))) {
              return window.AndroidStorageBridge.getItem(String(key));
            }
          } catch (e) {}
        }
        return val;
      };

      Storage.prototype.setItem = function(key, value) {
        var k = String(key);
        var v = String(value);
        if (this === window.localStorage && isBloatKey(k)) {
          try {
            if (window.AndroidStorageBridge.setItem(k, v)) {
              try { origRemoveItem.call(this, k); } catch (e0) {}
              return;
            }
          } catch (e1) {}
        }
        try {
          origSetItem.call(this, k, v);
          if (this === window.localStorage) {
            try { window.AndroidStorageBridge.removeItem(k); } catch (e2) {}
          }
        } catch (err) {
          if (this === window.localStorage) {
            sweepBloatToNative(this);
            try {
              origSetItem.call(this, k, v);
              try { window.AndroidStorageBridge.removeItem(k); } catch (e3) {}
              return;
            } catch (err2) {
              try {
                if (window.AndroidStorageBridge.setItem(k, v)) {
                  try { origRemoveItem.call(this, k); } catch (e4) {}
                  return;
                }
              } catch (e5) {}
            }
          }
          throw err;
        }
      };

      Storage.prototype.removeItem = function(key) {
        origRemoveItem.call(this, key);
        if (this === window.localStorage && key) {
          try { window.AndroidStorageBridge.removeItem(String(key)); } catch (e) {}
        }
      };

      Storage.prototype.clear = function() {
        origClear.call(this);
        if (this === window.localStorage) {
          try { window.AndroidStorageBridge.clearAll(); } catch (e) {}
        }
      };

      // Immediately free bloat already sitting inside WebView localStorage
      sweepBloatToNative(window.localStorage);

      // Re-apply visual branding/preferences if any had previously been overflowed
      try { if (typeof applyUpiQrBg === 'function') applyUpiQrBg(); } catch (e) {}
      try { if (typeof paintUpiBgPreview === 'function') paintUpiBgPreview(); } catch (e) {}
      try { if (typeof applyShopAvatar === 'function') applyShopAvatar(); } catch (e) {}
      try { if (typeof loadClockPreferences === 'function') loadClockPreferences(); } catch (e) {}
    } catch (e) {}
  }

  // 6) File input hardening: fix empty MIME types from some Android gallery pickers and
  // reset image input value after read so re-selecting the same image always fires onchange.
  if (!window.__stFileInputFixReady) {
    window.__stFileInputFixReady = true;
    document.addEventListener('change', function(e) {
      var el = e.target;
      if (!el || el.tagName !== 'INPUT' || el.type !== 'file') return;
      try {
        var accept = (el.accept || '').toLowerCase();
        if (accept.indexOf('image') !== -1 && el.files && el.files.length > 0) {
          for (var i = 0; i < el.files.length; i++) {
            var f = el.files[i];
            if (f && !f.type) {
              try {
                Object.defineProperty(f, 'type', { value: 'image/jpeg', configurable: true });
              } catch (e1) {}
            }
          }
          setTimeout(function() {
            try { el.value = ''; } catch (e2) {}
          }, 2500);
        }
      } catch (err) {}
    }, true);
  }

  // 7) Clipboard & Web Share API polyfills for Android WebView
  if (!window.__stShareClipReady) {
    window.__stShareClipReady = true;
    if (window.AndroidClipboardBridge) {
      try {
        if (!navigator.clipboard) {
          Object.defineProperty(navigator, 'clipboard', {
            configurable: true,
            value: {
              writeText: function(txt) {
                return window.AndroidClipboardBridge.copyText(String(txt || ''))
                  ? Promise.resolve()
                  : Promise.reject(new Error('Clipboard unavailable'));
              }
            }
          });
        } else if (typeof navigator.clipboard.writeText === 'function') {
          var origWriteText = navigator.clipboard.writeText.bind(navigator.clipboard);
          navigator.clipboard.writeText = function(txt) {
            return origWriteText(txt).catch(function() {
              if (window.AndroidClipboardBridge && window.AndroidClipboardBridge.copyText(String(txt || ''))) {
                return Promise.resolve();
              }
              return Promise.reject(new Error('Clipboard failed'));
            });
          };
        }
      } catch (e) {}
    }

    if (!navigator.share && (window.AndroidShareBridge || window.AndroidDownloadBridge)) {
      try {
        navigator.canShare = function(data) {
          return !!(data && (data.text || data.title || data.url || (data.files && data.files.length)));
        };
        navigator.share = function(data) {
          return new Promise(function(resolve, reject) {
            try {
              if (data && data.files && data.files.length && window.AndroidDownloadBridge) {
                var file = data.files[0];
                var reader = new FileReader();
                reader.onloadend = function() {
                  if (reader.result) {
                    window.AndroidDownloadBridge.saveBase64File(
                      reader.result,
                      file.name || (data.title || 'Sumaiya_Telecom_Share'),
                      file.type || 'application/octet-stream'
                    );
                    resolve();
                  } else {
                    reject(new Error('Failed to read file'));
                  }
                };
                reader.onerror = function() { reject(new Error('File read error')); };
                reader.readAsDataURL(file);
                return;
              }
              if (window.AndroidShareBridge) {
                window.AndroidShareBridge.shareText(
                  String((data && data.title) || ''),
                  String((data && data.text) || ''),
                  String((data && data.url) || '')
                );
                resolve();
                return;
              }
              reject(new Error('Share unavailable'));
            } catch (err) {
              reject(err);
            }
          });
        };
      } catch (e) {}
    }
  }
})();
""".trimIndent()

@SuppressLint("ClickableViewAccessibility")
private class SwipeFriendlyWebView(context: Context) : WebView(context) {
    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = kotlin.math.abs(event.x - downX)
                val dy = kotlin.math.abs(event.y - downY)
                if (dx > dy) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
        }
        return super.onTouchEvent(event)
    }
}

private class AndroidDownloadBridge(private val context: Context) {
    @JavascriptInterface
    fun saveBase64File(dataUrlOrBase64: String, suggestedName: String, mimeType: String) {
        runCatching {
            val header = if (dataUrlOrBase64.startsWith("data:") && dataUrlOrBase64.contains(",")) {
                dataUrlOrBase64.substringBefore(",")
            } else {
                ""
            }
            val cleanMime = mimeType.ifBlank {
                if (header.startsWith("data:")) {
                    header.substringAfter("data:").substringBefore(";").ifBlank { "application/octet-stream" }
                } else {
                    "application/octet-stream"
                }
            }
            val payload = if (dataUrlOrBase64.contains(",")) {
                dataUrlOrBase64.substringAfter(",")
            } else {
                dataUrlOrBase64
            }
            val isBase64 = header.isEmpty() || header.contains(";base64", ignoreCase = true)
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }

            var safeName = suggestedName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "Sumaiya_Telecom_Backup_${System.currentTimeMillis()}" }
            if (cleanMime.contains("json", ignoreCase = true) && !safeName.endsWith(".json", ignoreCase = true)) {
                safeName = "${safeName.substringBeforeLast('.')}.json"
            } else if (cleanMime.contains("pdf", ignoreCase = true) && !safeName.endsWith(".pdf", ignoreCase = true)) {
                safeName = "${safeName.substringBeforeLast('.')}.pdf"
            }

            val downloadsCacheDir = File(context.cacheDir, "downloads").apply { mkdirs() }
            val cachedFile = File(downloadsCacheDir, safeName)
            cachedFile.writeBytes(bytes)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, cleanMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    }
                }
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cachedFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = if (cleanMime.contains("json", ignoreCase = true)) "application/json" else cleanMime
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Save or Share $safeName").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)

            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Saved to Downloads: $safeName", Toast.LENGTH_LONG).show()
            }
        }.onFailure { err ->
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Download failed: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private class AndroidContactBridge(
    private val onPickRequested: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun openContactPicker(requestId: String) {
        mainHandler.post {
            onPickRequested(requestId)
        }
    }
}

private class AndroidStorageBridge(private val context: Context) {
    private val dir = File(context.filesDir, "st_kv_overflow").apply { mkdirs() }
    private val lock = Any()

    private fun fileForKey(key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(dir, "$hex.dat")
    }

    @JavascriptInterface
    fun hasKey(key: String): Boolean = synchronized(lock) {
        runCatching { fileForKey(key).exists() }.getOrDefault(false)
    }

    @JavascriptInterface
    fun getItem(key: String): String? = synchronized(lock) {
        runCatching {
            val file = fileForKey(key)
            if (!file.exists()) null else file.readText(Charsets.UTF_8)
        }.getOrNull()
    }

    @JavascriptInterface
    fun setItem(key: String, value: String): Boolean = synchronized(lock) {
        runCatching {
            dir.mkdirs()
            val target = fileForKey(key)
            val tmp = File(dir, "${target.name}.tmp")
            tmp.writeText(value, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeText(value, Charsets.UTF_8)
                tmp.delete()
            }
            true
        }.getOrDefault(false)
    }

    @JavascriptInterface
    fun removeItem(key: String) {
        synchronized(lock) {
            runCatching {
                val f = fileForKey(key)
                if (f.exists()) f.delete()
            }
        }
    }

    @JavascriptInterface
    fun clearAll() {
        synchronized(lock) {
            runCatching {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }
}

private class AndroidClipboardBridge(private val context: Context) {
    @JavascriptInterface
    fun copyText(text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Sumaiya Telecom", text))
            true
        }.getOrDefault(false)
    }
}

private class AndroidShareBridge(private val context: Context) {
    @JavascriptInterface
    fun shareText(title: String, text: String, url: String) {
        val body = listOf(title, text, url).filter { it.isNotBlank() }.joinToString("\n")
        if (body.isBlank()) return
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, title.ifBlank { "Share" }).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}

private fun queryPickedContact(context: Context, uri: Uri): Pair<String, String>? {
    // 1. Try Phone.CONTENT_URI columns directly (returns selected phone number + name)
    context.contentResolver.query(
        uri,
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        ),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
            val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
            val cleanNum = rawNum.replace(Regex("[\\s\\-()]+"), "")
            if (name.isNotEmpty() || cleanNum.isNotEmpty()) {
                return name to cleanNum
            }
        }
    }

    // 2. Fallback if device returned a top-level Contact URI (Contacts.CONTENT_URI)
    context.contentResolver.query(
        uri,
        arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
        ),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
            var cleanNum = ""
            if (contactId.isNotEmpty()) {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { pCursor ->
                    if (pCursor.moveToFirst()) {
                        val pIdx = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        if (pIdx >= 0) {
                            cleanNum = pCursor.getString(pIdx).orEmpty().replace(Regex("[\\s\\-()]+"), "").trim()
                        }
                    }
                }
            }
            if (name.isNotEmpty() || cleanNum.isNotEmpty()) {
                return name to cleanNum
            }
        }
    }
    return null
}

private fun handleExternalUri(context: Context, uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    val isExternalHost = host == "wa.me" || host == "api.whatsapp.com"
    val isExternalScheme = scheme in listOf("tel", "mailto", "upi", "whatsapp", "sms", "geo")

    if (scheme == "intent") {
        return runCatching {
            val parsed = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(parsed)
            true
        }.getOrDefault(true)
    }

    if (isExternalScheme || isExternalHost) {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(true)
    }
    return false
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAppScreen(
    url: String = DEFAULT_WEB_APP_URL,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var loadingProgress by remember { mutableIntStateOf(0) }
    var isErrorState by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraCaptureRequest by remember { mutableStateOf(false) }
    var pendingCameraRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    var pendingContactRequestId by remember { mutableStateOf<String?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }

    // Reference holder so launchers can evaluate JS on the WebView safely
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    fun deliverContactToWebView(reqId: String, name: String, phone: String) {
        val wv = webViewRef.value ?: return
        val script = "window.__stOnContactPicked && window.__stOnContactPicked(${JSONObject.quote(reqId)}, ${JSONObject.quote(name)}, ${JSONObject.quote(phone)});"
        wv.evaluateJavascript(script, null)
    }

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val cb = pendingFileCallback
        val uri = pendingCaptureUri
        pendingFileCallback = null
        pendingCaptureUri = null
        if (cb == null) return@rememberLauncherForActivityResult

        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            cb.onReceiveValue(arrayOf(uri))
        } else {
            cb.onReceiveValue(null)
        }
    }

    fun startCameraIntentNow() {
        val cb = pendingFileCallback ?: return
        val outUri = runCatching {
            val dir = File(context.cacheDir, "downloads").apply { mkdirs() }
            val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        if (outUri == null) {
            pendingFileCallback = null
            cb.onReceiveValue(null)
            return
        }

        pendingCaptureUri = outUri
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, outUri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            captureLauncher.launch(intent)
        }.onFailure {
            pendingCaptureUri = null
            pendingFileCallback = null
            cb.onReceiveValue(null)
            Toast.makeText(context, "Camera app not available.", Toast.LENGTH_SHORT).show()
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        if (cb == null) return@rememberLauncherForActivityResult

        val uris = if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val clipData = result.data?.clipData
            if (clipData != null && clipData.itemCount > 0) {
                Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
            } else {
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
                    ?: result.data?.data?.let { arrayOf(it) }
            }
        } else {
            null
        }
        cb.onReceiveValue(uris)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val req = pendingCameraRequest
        pendingCameraRequest = null
        if (req != null) {
            if (granted) req.grant(req.resources) else req.deny()
        }

        if (pendingCameraCaptureRequest) {
            pendingCameraCaptureRequest = false
            if (granted) {
                startCameraIntentNow()
            } else {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = null
                Toast.makeText(context, "Camera permission denied.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val reqId = pendingContactRequestId ?: return@rememberLauncherForActivityResult
        val dataUri = result.data?.data
        if (result.resultCode != Activity.RESULT_OK || dataUri == null) {
            pendingContactRequestId = null
            deliverContactToWebView(reqId, "", "")
            return@rememberLauncherForActivityResult
        }

        try {
            val picked = queryPickedContact(context, dataUri)
            pendingContactRequestId = null
            if (picked != null) {
                deliverContactToWebView(reqId, picked.first, picked.second)
            } else {
                deliverContactToWebView(reqId, "", "")
            }
        } catch (_: SecurityException) {
            pendingContactRequestId = null
            deliverContactToWebView(reqId, "", "")
            Toast.makeText(context, "Please allow Contacts permission to select number.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            pendingContactRequestId = null
            deliverContactToWebView(reqId, "", "")
        }
    }

    fun launchSystemContactPicker(reqId: String) {
        val phoneIntent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        val fallbackIntent = Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)
        val started = runCatching {
            contactPickerLauncher.launch(phoneIntent)
            true
        }.getOrElse {
            runCatching {
                contactPickerLauncher.launch(fallbackIntent)
                true
            }.getOrDefault(false)
        }
        if (!started) {
            pendingContactRequestId = null
            deliverContactToWebView(reqId, "", "")
            Toast.makeText(context, "No Contacts app available.", Toast.LENGTH_SHORT).show()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val reqId = pendingContactRequestId ?: return@rememberLauncherForActivityResult
        // Even if user declined broad READ_CONTACTS, ACTION_PICK Phone.CONTENT_URI can still work via URI grant
        launchSystemContactPicker(reqId)
    }

    fun openAndroidPhonebookForWeb(reqId: String) {
        pendingContactRequestId = reqId
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasContactsPerm) {
            launchSystemContactPicker(reqId)
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val webView = remember {
        SwipeFriendlyWebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isScrollbarFadingEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = userAgentString.replace("; wv", "")
            }

            addJavascriptInterface(AndroidDownloadBridge(context.applicationContext), "AndroidDownloadBridge")
            addJavascriptInterface(
                AndroidContactBridge { reqId -> openAndroidPhonebookForWeb(reqId) },
                "AndroidContactBridge"
            )
            addJavascriptInterface(AndroidStorageBridge(context.applicationContext), "AndroidStorageBridge")
            addJavascriptInterface(AndroidClipboardBridge(context.applicationContext), "AndroidClipboardBridge")
            addJavascriptInterface(AndroidShareBridge(context.applicationContext), "AndroidShareBridge")

            setDownloadListener(DownloadListener { dlUrl, _, contentDisposition, mimeType, _ ->
                when {
                    dlUrl.startsWith("data:") -> {
                        val fallbackExt = when {
                            mimeType.contains("json", ignoreCase = true) || dlUrl.contains("json", ignoreCase = true) -> "Sumaiya_Telecom_Backup.json"
                            mimeType.contains("pdf", ignoreCase = true) -> "Sumaiya_Telecom_Report.pdf"
                            else -> URLUtil.guessFileName(dlUrl, contentDisposition, mimeType)
                        }
                        AndroidDownloadBridge(context.applicationContext).saveBase64File(dlUrl, fallbackExt, mimeType)
                    }
                    dlUrl.startsWith("blob:") -> {
                        val guessed = when {
                            mimeType.contains("json", ignoreCase = true) -> "Sumaiya_Telecom_Backup_${System.currentTimeMillis()}.json"
                            mimeType.contains("pdf", ignoreCase = true) -> "Sumaiya_Telecom_Report_${System.currentTimeMillis()}.pdf"
                            else -> URLUtil.guessFileName("export", contentDisposition, mimeType)
                        }
                        val safeMime = mimeType.replace("'", "")
                        val safeFile = guessed.replace("'", "")
                        val script = """
                            (function() {
                              fetch('$dlUrl')
                                .then(function(r) { return r.blob(); })
                                .then(function(blob) {
                                  var reader = new FileReader();
                                  reader.onloadend = function() {
                                    if (window.AndroidDownloadBridge && reader.result) {
                                      window.AndroidDownloadBridge.saveBase64File(reader.result, '$safeFile', blob.type || '$safeMime');
                                    }
                                  };
                                  reader.readAsDataURL(blob);
                                });
                            })();
                        """.trimIndent()
                        evaluateJavascript(script, null)
                    }
                    else -> {
                        runCatching {
                            val fileName = URLUtil.guessFileName(dlUrl, contentDisposition, mimeType)
                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                            val request = DownloadManager.Request(Uri.parse(dlUrl)).apply {
                                setTitle(fileName)
                                setMimeType(mimeType)
                                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                            }
                            dm.enqueue(request)
                            Toast.makeText(context, "Downloading $fileName", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            handleExternalUri(context, Uri.parse(dlUrl))
                        }
                    }
                }
            })

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                    isErrorState = false
                    canGoBack = view?.canGoBack() == true
                }

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    canGoBack = view?.canGoBack() == true
                    CookieManager.getInstance().flush()
                    view?.evaluateJavascript(WEBVIEW_NATIVE_BRIDGE_JS, null)
                }

                override fun onPageCommitVisible(view: WebView?, pageUrl: String?) {
                    isErrorState = false
                    view?.evaluateJavascript(WEBVIEW_NATIVE_BRIDGE_JS, null)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return handleExternalUri(context, request?.url)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    val code = error?.errorCode ?: 0
                    val isRealNetworkError = code != ERROR_UNSUPPORTED_SCHEME && code != -3
                    if (request?.isForMainFrame == true && isRealNetworkError) {
                        isErrorState = true
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    loadingProgress = newProgress
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = filePathCallback

                    val wantsCapture = fileChooserParams?.isCaptureEnabled == true
                    val acceptsImage = fileChooserParams?.acceptTypes.orEmpty()
                        .any { it.contains("image", ignoreCase = true) || it == "*/*" || it.isBlank() }

                    if (wantsCapture && acceptsImage) {
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            startCameraIntentNow()
                        } else {
                            pendingCameraCaptureRequest = true
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                        return true
                    }

                    val acceptTypes = fileChooserParams?.acceptTypes.orEmpty()
                    val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                    val wantsJson = acceptTypes.any { it.contains("json", ignoreCase = true) }
                    val wantsPdf = acceptTypes.any { it.contains("pdf", ignoreCase = true) }
                    val wantsOnlyImages = !wantsJson && !wantsPdf &&
                        acceptTypes.any { it.contains("image", ignoreCase = true) }

                    val intent = when {
                        wantsJson -> {
                            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                                putExtra(
                                    Intent.EXTRA_MIME_TYPES,
                                    arrayOf("application/json", "text/json", "text/plain", "application/octet-stream", "*/*")
                                )
                                if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }
                        }
                        wantsPdf -> {
                            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                                putExtra(
                                    Intent.EXTRA_MIME_TYPES,
                                    arrayOf("application/pdf", "application/x-pdf", "application/octet-stream", "*/*")
                                )
                                if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }
                        }
                        wantsOnlyImages -> {
                            val imgPick = Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "image/*"
                                if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }
                            Intent.createChooser(imgPick, "Choose Image")
                        }
                        else -> {
                            val baseIntent = runCatching {
                                fileChooserParams?.createIntent()?.apply {
                                    if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                                }
                            }.getOrNull() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                                if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }
                            Intent.createChooser(baseIntent, "Choose File")
                        }
                    }

                    return runCatching {
                        fileChooserLauncher.launch(intent)
                        true
                    }.getOrElse {
                        val fallbackIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = if (wantsOnlyImages) "image/*" else "*/*"
                            if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                        runCatching {
                            fileChooserLauncher.launch(fallbackIntent)
                            true
                        }.getOrElse {
                            pendingFileCallback = null
                            filePathCallback?.onReceiveValue(null)
                            false
                        }
                    }
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val needsCamera = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                    if (needsCamera) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            request.grant(request.resources)
                        } else {
                            pendingCameraRequest?.deny()
                            pendingCameraRequest = request
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    } else {
                        request.grant(request.resources)
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    val childWebView = WebView(context).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            setSupportMultipleWindows(true)
                            javaScriptCanOpenWindowsAutomatically = true
                            userAgentString = userAgentString.replace("; wv", "")
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                child: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val handled = handleExternalUri(context, request?.url)
                                if (handled) {
                                    popupWebView = null
                                }
                                return handled
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                popupWebView = null
                            }
                        }
                    }
                    popupWebView = childWebView
                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                    transport?.webView = childWebView
                    resultMsg?.sendToTarget()
                    return true
                }
            }

            webViewRef.value = this
            loadUrl(url)
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webView.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    webView.onPause()
                    CookieManager.getInstance().flush()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            pendingCameraRequest?.deny()
            pendingCameraRequest = null
            popupWebView = null
            webViewRef.value = null
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler(enabled = popupWebView != null || canGoBack) {
        val activePopup = popupWebView
        if (activePopup != null) {
            if (activePopup.canGoBack()) {
                activePopup.goBack()
            } else {
                popupWebView = null
            }
        } else if (webView.canGoBack()) {
            webView.goBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("sumaiya_webview")
        )

        if (loadingProgress in 1..99 && !isErrorState) {
            LinearProgressIndicator(
                progress = { loadingProgress / 100f },
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter)
            )
        }

        if (isErrorState) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_art),
                            contentDescription = stringResource(R.string.cd_shop_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                        )
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = stringResource(R.string.webview_offline_title),
                            fontFamily = OrbitronFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.webview_offline_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                isErrorState = false
                                webView.loadUrl(url)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("webview_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.webview_retry),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val activePopup = popupWebView
    if (activePopup != null) {
        DisposableEffect(activePopup) {
            onDispose {
                activePopup.stopLoading()
                activePopup.destroy()
            }
        }
        Dialog(
            onDismissRequest = { popupWebView = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(8.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { popupWebView = null }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close_popup)
                            )
                        }
                    }
                    AndroidView(
                        factory = { activePopup },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
