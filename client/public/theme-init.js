;(function () {
  function readStoredValue(key, fallback) {
    var stored = localStorage.getItem(key)
    if (stored === null) return fallback
    var value = stored
    try {
      value = JSON.parse(stored)
    } catch {
      value = stored
    }
    return typeof value === 'string' ? value : fallback
  }

  // Mirrors STANDALONE_ROUTE_PREFIXES in src/lib/theme-styles.ts; theme-init.spec.ts keeps them equal.
  var STANDALONE_ROUTE_PREFIXES = ['/read/', '/login', '/register', '/setup', '/forgot-password', '/reset-password', '/oauth2-callback', '/magic']
  // Mirrors the styles with glowSpill in src/lib/theme-styles.ts; theme-init.spec.ts keeps them equal.
  var GLOW_SPILL_STYLES = ['nostalgia']

  function isAppShellPath(path) {
    for (var i = 0; i < STANDALONE_ROUTE_PREFIXES.length; i++) {
      var prefix = STANDALONE_ROUTE_PREFIXES[i]
      if (path === prefix || path.indexOf(prefix.charAt(prefix.length - 1) === '/' ? prefix : prefix + '/') === 0) return false
    }
    return true
  }

  var root = document.documentElement
  // Only the Leafbound 0.2.0 WebView app sent this user agent. Current installs are the native
  // Android app (no WebView), so this branch is dead there and exists solely to keep a 0.2.0
  // install that has not yet upgraded working against the current client.
  if (navigator.userAgent.includes(' LeafboundAndroid/')) {
    root.setAttribute('data-leafbound-android', '')
    // Also restrict redirects and WebSockets which WebView request interception cannot reliably see.
    var policy = document.createElement('meta')
    policy.httpEquiv = 'Content-Security-Policy'
    policy.content =
      "default-src 'self'; base-uri 'self'; form-action 'self'; object-src 'none'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self' 'unsafe-inline' blob:; img-src 'self' data: blob:; font-src 'self' data: blob:; frame-src 'self' blob:; media-src 'self' data: blob:; worker-src 'self' blob:; connect-src 'self' blob: wss://" +
      location.host
    document.head.appendChild(policy)
  }
  var theme = readStoredValue('theme', 'system')
  var accent = readStoredValue('accent', 'teal')
  var radius = readStoredValue('radius', 'default')
  var style = readStoredValue('style', 'nostalgia')
  var surfacePalette = readStoredValue('surfacePalette', 'sepia')
  var rawReach = localStorage.getItem('glowReach')
  var storedReach = rawReach === null ? 0 : Number(rawReach)
  var glowReach = isFinite(storedReach) ? Math.min(200, Math.max(0, storedReach)) : 0
  var glowTexture = readStoredValue('glowTexture', 'galaxy')
  var systemDark = typeof window.matchMedia === 'function' && window.matchMedia('(prefers-color-scheme: dark)').matches
  var isDark = theme === 'dark' || (theme !== 'light' && systemDark)
  if (isDark) root.classList.add('dark')
  root.classList.add('accent-' + accent)
  if (radius !== 'default') root.classList.add('radius-' + radius)
  var appliedStyle = isAppShellPath(window.location.pathname) ? style : 'bookorbit'
  root.setAttribute('data-style', appliedStyle)
  root.setAttribute('data-surface', surfacePalette)
  root.style.setProperty('--glow-reach', String(glowReach / 100))
  root.setAttribute('data-glow', glowReach > 0 ? 'on' : 'off')
  // The panel light also stays off where CSS does (iOS WebKit, see main.css); the store sets the same.
  var fixedBackgroundsWork = !(typeof CSS !== 'undefined' && CSS.supports && CSS.supports('-webkit-touch-callout', 'none'))
  if (glowReach > 100 && fixedBackgroundsWork && GLOW_SPILL_STYLES.indexOf(appliedStyle) !== -1) root.setAttribute('data-glow-spill', '')
  root.setAttribute('data-glow-texture', glowTexture)
})()
