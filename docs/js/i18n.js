(() => {
  const STORAGE_KEY = 'topup-lang';
  const SUPPORTED = ['en', 'es'];

  const normalizeLang = (val) => {
    if (!val) return null;
    const lower = String(val).toLowerCase().trim();
    if (SUPPORTED.includes(lower)) return lower;
    if (lower.startsWith('es')) return 'es';
    if (lower.startsWith('en')) return 'en';
    return null;
  };

  const getUrlLang = () => {
    try {
      const param = new URLSearchParams(window.location.search).get('lang');
      return normalizeLang(param);
    } catch (_) {
      return null;
    }
  };

  const getStoredLang = () => {
    try {
      return normalizeLang(localStorage.getItem(STORAGE_KEY));
    } catch (_) {
      return null;
    }
  };

  const detectInitialLang = () =>
    getUrlLang() || getStoredLang() || normalizeLang(navigator.language) || 'en';

  const TRANSLATIONS = {
    en: {
      // Shared nav & footer
      'nav.home': 'Home',
      'nav.setup': 'Setup',
      'nav.guide': 'User Guide',
      'nav.docs': 'Documentation',
      'nav.github': 'GitHub',
      'nav.faq': 'FAQ',
      'nav.privacy': 'Privacy Policy',
      'nav.license': 'License',
      'nav.contact': 'Contact',
      'footer.boring': 'The boring stuff',
      'footer.disclaimer': 'TopUp Battery is an independent open-source tool not affiliated with Google LLC.',
      'footer.developed': 'Typed out by <strong>Victor Villena</strong> (mostly)',

      // Page titles
      'title.index': 'TopUp Battery for Pixel',
      'title.guide': 'User Guide · TopUp Battery for Pixel',
      'title.docs': 'Documentation · TopUp Battery for Pixel',
      'title.privacy': 'Privacy Policy · TopUp Battery for Pixel',
      'title.license': 'License · TopUp Battery for Pixel',

      // Index page
      'index.tagline': 'Bypass Pixel’s charging limit<br class="mobile-break" /> once with a single tap.',
      'index.comingSoon': 'Coming soon',
      'index.githubNote': '...inspect every<br />single line',
      'index.obtainiumNote': '...who even<br />uses this?',
      'index.fdroidNote': '...pure FOSS<br />takes patience',
      'index.playNote': '...or whenever<br />Google approves it',
      'index.stageText': '<strong>100% when you need it.</strong> Back to 80% automatically in 24h.',
      'index.meta.android': 'Android 15+',
      'index.meta.noRoot': 'No Root',
      'index.meta.offline': '100% Offline',
      'index.meta.tile': 'Quick Settings Tile',
      'index.how.title': 'How it works',
      'index.how.s1.title': 'Grant once',
      'index.how.s1.desc': 'Use Shizuku or ADB (no root needed) to grant <code>WRITE_SECURE_SETTINGS</code>.',
      'index.how.s2.title': 'Tap for 100%',
      'index.how.s2.desc': 'Use the app or Quick Settings tile to lift the 80% cap for 24 hours.',
      'index.how.s3.title': 'Auto-restores',
      'index.how.s3.desc': 'After 24 hours (once unplugged)—or on cancel—your Pixel returns to 80% automatically.',
      'index.screens.title': 'What it looks like',
      'index.screens.spoiler': '(spoiler: eye candy)',
      'index.screens.c1': '80% Limit Active',
      'index.screens.c2': '100% Top-Up Active',
      'index.screens.c3': 'Quick Settings Tile',
      'index.screens.c4': 'Countdown Notification',
      'index.screens.c5': 'Charging Optimization',
      'index.screens.c6': 'Light & Dark Theme',
      'index.features.title': 'Built for Pixel',
      'index.features.f1.title': 'Quick Tile',
      'index.features.f1.desc': 'One tap from the notification shade.',
      'index.features.f2.title': 'Live Countdown',
      'index.features.f2.desc': 'Notification timer with instant cancel.',
      'index.features.f3.title': 'Zero Tracking',
      'index.features.f3.desc': 'No internet permission. Pure local state.',
      'index.features.f3.tooltip': 'I literally couldn\'t spy on you if I tried.',
      'index.features.f4.title': 'EN / ES Ready',
      'index.features.f4.desc': 'Per-app language support on Android 13+.',
      'index.setup.title': 'One-<em>pain</em> setup',
      'index.setup.desc': 'Use <strong>Shizuku</strong> directly on your Pixel, or run this ADB command once from your computer:',
      'index.setup.copy': 'Copy',
      'index.setup.copied': 'Done!',
      'index.faq.title': 'Frequently asked... whatever',
      'index.faq.q1': 'Why not just toggle it in Android Settings?',
      'index.faq.a1': 'You totally can. Until you forget to turn it back on for three weeks. TopUp Battery lets you charge to 100% for 24 hours with a single tap and automatically restores your 80% limit afterward.',
      'index.faq.q2': 'Do I need root, and what is Shizuku?',
      'index.faq.a2': 'No root is required. TopUp Battery only needs <code>WRITE_SECURE_SETTINGS</code>, which you grant once via ADB or <strong>Shizuku</strong>—a trusted, open-source tool that uses Android’s built-in Wireless debugging to grant the permission directly on your phone. Once granted, you can stop or uninstall Shizuku.',
      'index.faq.q3': 'Why does the app show "80% limit disabled"?',
      'index.faq.a3': 'TopUp (24h) only activates when <strong>Limit to 80%</strong> is enabled. Tap <strong>Open charging optimization</strong> (or the <strong>Charging optimization</strong> card) to turn on <strong>Limit to 80%</strong> directly in TopUp Battery’s built-in Charging optimization screen.',
      'index.faq.q4': 'What if I change battery settings manually or Android updates?',
      'index.faq.a4': 'Manage your charging optimization from TopUp Battery’s built-in Charging optimization screen so the app always stays in sync—Android restricts third-party apps from reading manual changes made in System Settings unless Shizuku is running. Note that because the app relies on internal system settings (<code>charge_optimization_mode</code>), a future Android update from Google could alter or restrict that parameter.',
      'index.faq.q5': 'What\'s the catch? Do you steal my data?',
      'index.faq.a5': 'No catch, and no data stolen. TopUp Battery is completely free and open-source, with no ads or in-app purchases. It doesn\'t even request the <code>INTERNET</code> permission, includes no tracking, and keeps everything strictly on your device. See the <a href="privacy.html" class="inline-link">Privacy Policy</a> for details.',
      'index.support.title': 'Like the app? Top up the dev.',
      'index.support.desc': 'Made for fun, kept free, and powered by questionable amounts of coffee. If you find it useful, any donation is greatly appreciated.*',
      'index.support.paypal': 'Top up via PayPal',
      'index.support.sponsors': 'GitHub Sponsors',
      'index.support.note': '* No pressure, the app works the exact same way if you keep your money.',

      // Guide page
      'guide.h1': 'User Guide',
      'guide.intro': 'Need to charge your Pixel to <strong>100%</strong> for a trip or a long day without forgetting to turn your <strong>80% limit</strong> back on? TopUp Battery handles it for you automatically.',
      'guide.s1.title': '1. Install the App',
      'guide.s1.li1': 'Download the latest <code>.apk</code> from <a href="https://github.com/villena/topupbattery/releases" target="_blank" rel="noopener noreferrer">GitHub Releases</a> on your Pixel.',
      'guide.s1.li2': 'Tap the downloaded file to install it (allow <strong>Install unknown apps</strong> if your browser asks).',
      'guide.s2.title': '2. One-Time Setup (No PC Needed)',
      'guide.s2.p': 'Android requires a one-time permission before the app can change your charging limit:',
      'guide.s2.li1': 'Install and start <strong>Shizuku</strong> from Google Play.',
      'guide.s2.li2': 'Open <strong>TopUp Battery</strong>, read the welcome notice, and tap <strong>Accept and continue</strong>.',
      'guide.s2.li3': 'Tap <strong>Open Shizuku</strong> (if Shizuku isn’t running yet) or <strong>Grant with Shizuku</strong>.',
      'guide.s2.tip': 'Once granted, you don’t need to keep Shizuku running for daily use.<br />Prefer using a PC with ADB? See the <a href="docs.html#setup">technical documentation</a>.',
      'guide.s3.title': '3. Daily Use',
      'guide.s3.li1': 'Open <strong>TopUp Battery</strong> and tap <strong>Start TopUp</strong>.',
      'guide.s3.li2': '<em>(Optional)</em> Inside the <strong>Charging optimization</strong> screen, turn on <strong>Adaptive Charging in TopUp</strong> if you want your Pixel to still pace overnight charging while allowing 100%.',
      'guide.s3.li3': 'After <strong>24 hours</strong>, your Pixel automatically goes back to the <strong>80% limit</strong> (if it’s charging when the timer ends, it waits until you unplug).',
      'guide.s3.earlyTitle': 'Want to stop early?',
      'guide.s3.earlyDesc': 'Tap <strong>Stop TopUp</strong> inside the app or in the notification, or tap the <strong>TopUp Battery</strong> Quick Settings tile.',
      'guide.s3.tileTitle': 'Quick Settings Shortcut',
      'guide.s3.tileDesc': 'After setup, tap <strong>Add Quick Settings tile</strong> on the main screen to pin <strong>TopUp Battery</strong> to your notification shade. Once added, that setup card disappears automatically.',
      'guide.s3.tileLi1': '<strong>Tap</strong> the tile to start or stop TopUp without opening the app.',
      'guide.s3.tileLi2': '<strong>Touch and hold</strong> the tile to jump straight to <strong>Charging optimization</strong>.',
      'guide.s4.title': '4. Changing Your Charging Mode',
      'guide.s4.p': 'Need to switch between <strong>Limit to 80%</strong>, <strong>Adaptive Charging</strong>, and <strong>Off</strong>?',
      'guide.s4.li1': 'Always tap the <strong>Charging optimization</strong> card inside <strong>TopUp Battery</strong> instead of Android System Settings.',
      'guide.s4.li2': 'That keeps the app in sync without needing Shizuku running in the background.',

      // Docs page
      'docs.toc.title': 'Contents',
      'docs.toc.overview': 'Overview',
      'docs.toc.how': 'How It Works',
      'docs.toc.setup': 'Setup & Permissions',
      'docs.toc.features': 'Features',
      'docs.toc.troubleshooting': 'Troubleshooting',
      'docs.h1': 'Documentation',
      'docs.lead': 'Technical and user guide for <strong>TopUp Battery for Pixel</strong> (Android 15+).',
      'docs.overview.title': 'Overview',
      'docs.overview.p': 'Google Pixel phones running Android 15+ include a native <strong>Limit to 80%</strong> charging optimization mode to reduce long-term battery wear. TopUp Battery provides a one-tap way to temporarily lift that limit to <strong>100% for 24 hours</strong> and automatically restore your previous setting afterward.',
      'docs.how.title': 'How It Works',
      'docs.how.p': 'The app reads and updates two native Android <code>Settings.Secure</code> keys:',
      'docs.how.thKey': 'Key',
      'docs.how.thVal': 'Values',
      'docs.how.thMean': 'Meaning',
      'docs.how.row1Mean': '<code>1</code> = 80% limit active; <code>0</code> = disabled.',
      'docs.how.row2Mean': 'Controls Adaptive Charging when the 80% limit is off.',
      'docs.how.sub': '24-Hour Auto-Restore & Safeguards',
      'docs.how.li1': '<strong>Deadline scheduling:</strong> Starting TopUp enqueues a unique <code>WorkManager</code> job (<code>ResetChargeLimitWorker</code>) delayed by 24 hours to restore your previous values. If the device is charging when it expires, TopUp waits until the charger is disconnected (via <code>PowerDisconnectedReceiver</code> and a periodic fallback check) before restoring the 80% limit and showing a completion notification.',
      'docs.how.li2': '<strong>In-app sync &amp; manual change detection:</strong> Use TopUp Battery\'s built-in <strong>Charging optimization</strong> screen (the <strong>Charging optimization</strong> card) so your state stays in sync without needing Shizuku running. When Shizuku is active (or on compatible builds), a <code>ContentObserver</code> and <code>JobScheduler</code> trigger (<code>SettingsChangeJobService</code>) also detect manual changes made in Android System Settings, cancel the timer, and alert you.',
      'docs.setup.title': 'Setup & Permissions',
      'docs.setup.p1': 'Modifying <code>Settings.Secure</code> requires <code>android.permission.WRITE_SECURE_SETTINGS</code>. Android does not allow normal apps to request this permission via a runtime dialog, so it must be granted once:',
      'docs.setup.opt1': 'Option 1: Shizuku (No PC)',
      'docs.setup.opt1.li1': 'Install and start <strong>Shizuku</strong> on your Pixel.',
      'docs.setup.opt1.li2': 'Open TopUp Battery, accept the welcome notice, and tap <strong>Grant with Shizuku</strong>.',
      'docs.setup.opt1.li3': 'Once granted, Shizuku does not need to stay running for daily use—only if you want TopUp Battery to read manual battery changes made in Android System Settings.',
      'docs.setup.opt2': 'Option 2: ADB (From PC)',
      'docs.setup.opt2.li1': 'Enable <strong>USB debugging</strong> or <strong>Wireless debugging</strong> in Developer options.',
      'docs.setup.opt2.li2': 'Run:',
      'docs.setup.revoke': 'To revoke the permission at any time:',
      'docs.setup.optTitle': 'Optional Permissions',
      'docs.setup.optLi': '<code>POST_NOTIFICATIONS</code>: Shows the 24-hour countdown notification with a <strong>Stop TopUp</strong> action, notifies when the 80% limit is restored, and alerts on external setting changes.',
      'docs.features.title': 'Features',
      'docs.features.li1': '<strong>Built-in Charging Optimization screen:</strong> Replicates Pixel\'s Charging optimization settings (accessible via the <strong>Charging optimization</strong> card) so you can switch between <em>Limit to 80%</em>, <em>Adaptive Charging</em>, and <em>Off</em> directly inside the app.',
      'docs.features.li2': '<strong>Adaptive Charging in TopUp:</strong> Choose inside the <strong>Charging optimization</strong> screen whether Adaptive Charging stays enabled during TopUp (24h) or turns off to charge straight to 100%.',
      'docs.features.li3': '<strong>Quick Settings Tile:</strong> Once permissions are granted, add the <em>TopUp</em> tile directly from the app (the setup card hides automatically once added) or from the Quick Settings edit menu to start or stop TopUp from anywhere.',
      'docs.features.li4': '<strong>Diagnostics:</strong> Under <em>The boring stuff &rarr; Permissions &amp; system</em>, use <strong>Copy diagnostic info</strong> to copy device, Android, permission, and raw setting values to the clipboard.',
      'docs.features.li5': '<strong>Per-app language:</strong> Supports English (default) and Spanish via Android\'s per-app language settings.',
      'docs.trouble.title': 'Troubleshooting',
      'docs.trouble.li1': '<strong>"80% limit disabled" shown in the app:</strong> TopUp Battery only enables TopUp (24h) when <strong>Limit to 80%</strong> is active. Tap <strong>Open charging optimization</strong> (or the <strong>Charging optimization</strong> card) to select <strong>Limit to 80%</strong> inside the app.',
      'docs.trouble.li2': '<strong>Welcome screen reappears:</strong> If <code>WRITE_SECURE_SETTINGS</code> is revoked, TopUp Battery detects it on launch/resume, clears any pending timer, and shows the welcome notice again.',
      'docs.trouble.li3': '<strong>Future Android updates:</strong> Because this relies on internal system keys, a future Android update from Google could change or restrict their behavior.',

      // Privacy page
      'privacy.h1': 'Privacy Policy',
      'privacy.updated': '<strong>Last updated:</strong> December 2026',
      'privacy.intro': 'TopUp Battery ("the App") is an independent, open-source utility for Google Pixel devices. Your privacy is fundamental to how the App is designed.',
      'privacy.s1.title': '1. Data Collection',
      'privacy.s1.p': 'TopUp Battery <strong>does not collect, store, transmit, or share</strong> any personal data, usage analytics, crash reports, device identifiers, or telemetry.',
      'privacy.s1.li1': 'The App does <strong>not</strong> include any third-party analytics, advertising, or tracking SDKs.',
      'privacy.s1.li2': 'The App does <strong>not</strong> request the <code>INTERNET</code> permission and makes <strong>no network connections</strong> on its own.',
      'privacy.s2.title': '2. Local Storage',
      'privacy.s2.p1': 'All app state is stored strictly locally on your device using Android <code>SharedPreferences</code> (<code>charge_limit_prefs</code>), including:',
      'privacy.s2.li1': 'The active 24-hour 100% charge override deadline (if any).',
      'privacy.s2.li2': 'Your previous battery optimization state so it can be restored automatically.',
      'privacy.s2.li3': 'User preferences (such as keeping Adaptive Charging enabled during an override, Quick Settings tile status, and welcome notice acceptance).',
      'privacy.s2.p2': 'This data never leaves your device and is deleted if you clear the App\'s data or uninstall the App.',
      'privacy.s3.title': '3. Permissions Used',
      'privacy.s3.li1': '<strong><code>WRITE_SECURE_SETTINGS</code></strong> <em>(required)</em>: Used solely to read and update Android\'s native charging optimization settings (<code>charge_optimization_mode</code> and <code>adaptive_charging_enabled</code>) between the 80% limit and a temporary 100% charge.',
      'privacy.s3.li2': '<strong><code>POST_NOTIFICATIONS</code></strong> <em>(optional)</em>: Used solely to display the active 24-hour 100% charge countdown notification, notify you when the 80% limit is restored, and alert you if system battery settings are changed manually while the timer is active.',
      'privacy.s3.li3': '<strong>Shizuku</strong> <em>(optional, one-time setup)</em>: Used only if you choose to grant <code>WRITE_SECURE_SETTINGS</code> directly on-device without a PC.',
      'privacy.s4.title': '4. Diagnostic Information',
      'privacy.s4.p': 'The <strong>Permissions &amp; system</strong> dialog includes a <strong>Copy diagnostic info</strong> button. When tapped, it copies technical device and app state information (device model, Android version, security patch, permission status, and battery setting values) to your local clipboard. Nothing is sent automatically; it is only shared if you choose to paste it (for example, when reporting an issue on GitHub).',
      'privacy.s5.title': '5. External Links',
      'privacy.s5.p': 'The App contains links to external web pages (such as the GitHub repository, license, and this privacy policy). Opening these links leaves the App and uses your device\'s web browser, which is governed by its own privacy practices.',
      'privacy.s6.title': '6. Changes to This Policy',
      'privacy.s6.p': 'Any updates to this Privacy Policy will be published in this file in the project repository.',

      // License page
      'license.h1': 'License',
      'license.intro': '<strong>TopUp Battery</strong> is dual-licensed:',
      'license.li1': '<strong>Open Source (GPLv3):</strong> Free to use, modify, and distribute under the terms of the <a href="https://www.gnu.org/licenses/gpl-3.0.html" target="_blank" rel="noopener noreferrer">GNU General Public License v3.0</a>.',
      'license.li2': '<strong>Commercial License:</strong> Available for individuals or organizations that wish to use, modify, or distribute this software in proprietary or closed-source products without the obligations of the GPLv3. <a href="https://forms.gle/hoSsW4EHcDJ98jiq7" target="_blank" rel="noopener noreferrer">Request a commercial license</a>.',
      'license.fullTitle': 'Full GPLv3 License Text',
      'license.fullNote': 'Licensed under the <strong>GNU General Public License v3.0 (GPLv3)</strong>. You can read the full license text in the <code>LICENSE</code> file of the repository or at <a href="https://www.gnu.org/licenses/gpl-3.0.txt" target="_blank" rel="noopener noreferrer">gnu.org/licenses/gpl-3.0.txt</a>.'
    },
    es: {
      // Shared nav & footer
      'nav.home': 'Inicio',
      'nav.setup': 'Configuración',
      'nav.guide': 'Guía de uso',
      'nav.docs': 'Documentación',
      'nav.github': 'GitHub',
      'nav.faq': 'FAQ',
      'nav.privacy': 'Política de privacidad',
      'nav.license': 'Licencia',
      'nav.contact': 'Contacto',
      'footer.boring': 'La parte aburrida',
      'footer.disclaimer': 'TopUp Battery es una herramienta independiente de código abierto no afiliada a Google LLC.',
      'footer.developed': 'Made by <strong>Victor Villena</strong> (más o menos)',

      // Page titles
      'title.index': 'TopUp Battery for Pixel',
      'title.guide': 'Guía de uso · TopUp Battery for Pixel',
      'title.docs': 'Documentación · TopUp Battery for Pixel',
      'title.privacy': 'Política de privacidad · TopUp Battery for Pixel',
      'title.license': 'Licencia · TopUp Battery for Pixel',

      // Index page
      'index.tagline': 'Salta el límite de carga de tu Pixel<br class="mobile-break" /> una vez con un solo toque.',
      'index.comingSoon': 'Próximamente',
      'index.githubNote': '...mira el código<br />si no te fías',
      'index.obtainiumNote': '...pero ¿esto<br />lo usa alguien?',
      'index.fdroidNote': '...el FOSS puro<br />lleva su tiempo',
      'index.playNote': '...o cuando Google<br />la apruebe',
      'index.stageText': '<strong>100% cuando lo necesitas.</strong> Vuelve al 80% automáticamente en 24h.',
      'index.meta.android': 'Android 15+',
      'index.meta.noRoot': 'Sin Root',
      'index.meta.offline': '100% Offline',
      'index.meta.tile': 'Ajustes Rápidos',
      'index.how.title': 'Cómo funciona',
      'index.how.s1.title': 'Concede una vez',
      'index.how.s1.desc': 'Usa Shizuku o ADB (sin root) para conceder <code>WRITE_SECURE_SETTINGS</code>.',
      'index.how.s2.title': 'Toca para 100%',
      'index.how.s2.desc': 'Usa la app o el mosaico de Ajustes Rápidos para quitar el límite del 80% durante 24 horas.',
      'index.how.s3.title': 'Vuelve solo',
      'index.how.s3.desc': 'Tras 24 horas (al desenchufar) —o al cancelar— tu Pixel vuelve al 80% automáticamente.',
      'index.screens.title': 'Así se ve',
      'index.screens.spoiler': '(spoiler: canela en rama)',
      'index.screens.c1': 'Límite al 80% activo',
      'index.screens.c2': 'TopUp 100% activo',
      'index.screens.c3': 'Mosaico en Ajustes Rápidos',
      'index.screens.c4': 'Notificación con cuenta atrás',
      'index.screens.c5': 'Optimización de carga',
      'index.screens.c6': 'Tema claro y oscuro',
      'index.features.title': 'Pensado para Pixel',
      'index.features.f1.title': 'Ajustes Rápidos',
      'index.features.f1.desc': 'Un toque desde el panel de notificaciones.',
      'index.features.f2.title': 'Cuenta atrás',
      'index.features.f2.desc': 'Temporizador en la notificación con cancelación instantánea.',
      'index.features.f3.title': 'Cero rastreo',
      'index.features.f3.desc': 'Sin permiso de Internet. Todo en tu dispositivo.',
      'index.features.f3.tooltip': 'Literalmente no podría espiarte aunque quisiera.',
      'index.features.f4.title': 'EN / ES nativo',
      'index.features.f4.desc': 'Soporte de idioma por app en Android 13+.',
      'index.setup.title': 'Configuración de <em>sufrimiento</em> único',
      'index.setup.desc': 'Usa <strong>Shizuku</strong> directamente en tu Pixel o ejecuta este comando ADB una vez desde tu ordenador:',
      'index.setup.copy': 'Copiar',
      'index.setup.copied': '¡Copiado!',
      'index.faq.title': 'Preguntas frecuen... o lo que sea',
      'index.faq.q1': '¿Por qué no cambiarlo en los Ajustes de Android y ya está?',
      'index.faq.a1': 'Puedes hacerlo perfectamente. Hasta que se te olvide volver a activarlo durante tres semanas. TopUp Battery te permite cargar al 100% durante 24 horas con un toque y restaura el límite del 80% automáticamente después.',
      'index.faq.q2': '¿Necesito root y qué es Shizuku?',
      'index.faq.a2': 'No hace falta root. TopUp Battery solo necesita <code>WRITE_SECURE_SETTINGS</code>, que concedes una vez por ADB o con <strong>Shizuku</strong>, una herramienta de código abierto fiable que usa la depuración inalámbrica de Android para conceder el permiso directamente en tu móvil. Una vez concedido, puedes detener o desinstalar Shizuku.',
      'index.faq.q3': '¿Por qué muestra "Límite al 80% desactivado"?',
      'index.faq.a3': 'TopUp (24h) solo se activa cuando <strong>Limitar al 80%</strong> está habilitado. Pulsa <strong>Abrir optimización de la carga</strong> (o la tarjeta de <strong>Optimización de la carga</strong>) para activar <strong>Limitar al 80%</strong> directamente desde la pantalla integrada de TopUp Battery.',
      'index.faq.q4': '¿Qué pasa si cambio los ajustes manualmente o se actualiza Android?',
      'index.faq.a4': 'Gestiona la optimización de la carga desde la pantalla integrada de TopUp Battery para mantener la app sincronizada; Android restringe a las apps de terceros la lectura de cambios manuales en Ajustes del sistema salvo que Shizuku esté activo. Ten en cuenta que, al depender de parámetros internos del sistema (<code>charge_optimization_mode</code>), una futura actualización de Android por parte de Google podría modificar o restringir su comportamiento.',
      'index.faq.q5': '¿Cuál es el truco? ¿Me robáis los datos?',
      'index.faq.a5': 'Ningún truco ni robo de datos. TopUp Battery es completamente gratuita y de código abierto, sin anuncios ni compras integradas. Ni siquiera pide permiso de <code>INTERNET</code>, no incluye rastreadores y guarda todo localmente en tu dispositivo. Consulta la <a href="privacy.html" class="inline-link">Política de privacidad</a> para más detalles.',
      'index.support.title': '¿Te gusta la app? Invítame a un café.',
      'index.support.desc': 'Hecha por diversión, gratis para siempre y a base de cantidades cuestionables de café. Si te resulta útil, cualquier donación se agradece enormemente.*',
      'index.support.paypal': 'Donar con PayPal',
      'index.support.sponsors': 'GitHub Sponsors',
      'index.support.note': '* Sin compromiso, la app funciona exactamente igual si te quedas tu dinero.',

      // Guide page
      'guide.h1': 'Guía de uso',
      'guide.intro': '¿Necesitas cargar tu Pixel al <strong>100%</strong> para un viaje o un día largo sin olvidarte de reactivar el <strong>límite al 80%</strong>? TopUp Battery se encarga automáticamente.',
      'guide.s1.title': '1. Instala la app',
      'guide.s1.li1': 'Descarga el último <code>.apk</code> desde <a href="https://github.com/villena/topupbattery/releases" target="_blank" rel="noopener noreferrer">GitHub Releases</a> en tu Pixel.',
      'guide.s1.li2': 'Pulsa el archivo descargado para instalarlo (permite <strong>Instalar aplicaciones desconocidas</strong> si el navegador te lo pide).',
      'guide.s2.title': '2. Configuración inicial (sin PC)',
      'guide.s2.p': 'Android requiere un permiso único antes de que la app pueda modificar tu límite de carga:',
      'guide.s2.li1': 'Instala e inicia <strong>Shizuku</strong> desde Google Play.',
      'guide.s2.li2': 'Abre <strong>TopUp Battery</strong>, lee el aviso de bienvenida y pulsa <strong>Aceptar y continuar</strong>.',
      'guide.s2.li3': 'Pulsa <strong>Abrir Shizuku</strong> (si Shizuku aún no está activo) o <strong>Conceder con Shizuku</strong>.',
      'guide.s2.tip': 'Una vez concedido, no necesitas mantener Shizuku abierto en el día a día.<br />¿Prefieres usar un PC con ADB? Consulta la <a href="docs.html#setup">documentación técnica</a>.',
      'guide.s3.title': '3. Uso diario',
      'guide.s3.li1': 'Abre <strong>TopUp Battery</strong> y pulsa <strong>Iniciar TopUp</strong>.',
      'guide.s3.li2': '<em>(Opcional)</em> Dentro de <strong>Optimización de la carga</strong>, activa <strong>Carga inteligente en TopUp</strong> si quieres que tu Pixel siga dosificando la carga nocturna permitiendo llegar al 100%.',
      'guide.s3.li3': 'Pasadas <strong>24 horas</strong>, tu Pixel volverá automáticamente al <strong>límite al 80%</strong> (si está cargando al cumplirse el tiempo, esperará a que lo desenchufes).',
      'guide.s3.earlyTitle': '¿Quieres detenerlo antes?',
      'guide.s3.earlyDesc': 'Pulsa <strong>Detener TopUp</strong> dentro de la app o en la notificación, o pulsa el mosaico <strong>TopUp Battery</strong> en Ajustes Rápidos.',
      'guide.s3.tileTitle': 'Acceso en Ajustes Rápidos',
      'guide.s3.tileDesc': 'Tras la configuración, pulsa <strong>Añadir mosaico a Ajustes Rápidos</strong> en la pantalla principal para fijar <strong>TopUp Battery</strong> en tu panel. Una vez añadido, esa tarjeta desaparecerá automáticamente.',
      'guide.s3.tileLi1': '<strong>Pulsa</strong> el mosaico para iniciar o detener TopUp sin abrir la app.',
      'guide.s3.tileLi2': '<strong>Mantén pulsado</strong> el mosaico para ir directamente a <strong>Optimización de la carga</strong>.',
      'guide.s4.title': '4. Cambiar el modo de carga',
      'guide.s4.p': '¿Necesitas alternar entre <strong>Limitar al 80%</strong>, <strong>Carga inteligente</strong> y <strong>Desactivado</strong>?',
      'guide.s4.li1': 'Pulsa siempre la tarjeta <strong>Optimización de la carga</strong> dentro de <strong>TopUp Battery</strong> en lugar de ir a Ajustes del sistema.',
      'guide.s4.li2': 'Así la app se mantiene sincronizada sin necesidad de tener Shizuku ejecutándose en segundo plano.',

      // Docs page
      'docs.toc.title': 'Índice',
      'docs.toc.overview': 'Resumen',
      'docs.toc.how': 'Cómo funciona',
      'docs.toc.setup': 'Configuración y permisos',
      'docs.toc.features': 'Características',
      'docs.toc.troubleshooting': 'Solución de problemas',
      'docs.h1': 'Documentación',
      'docs.lead': 'Guía técnica y de usuario de <strong>TopUp Battery for Pixel</strong> (Android 15+).',
      'docs.overview.title': 'Resumen',
      'docs.overview.p': 'Los teléfonos Google Pixel con Android 15+ incluyen un modo nativo de optimización de carga <strong>Limitar al 80%</strong> para reducir el desgaste de la batería a largo plazo. TopUp Battery ofrece una forma rápida de levantar ese límite al <strong>100% durante 24 horas</strong> con un toque y restaurar automáticamente el ajuste previo después.',
      'docs.how.title': 'Cómo funciona',
      'docs.how.p': 'La app lee y actualiza dos claves nativas de <code>Settings.Secure</code> en Android:',
      'docs.how.thKey': 'Clave',
      'docs.how.thVal': 'Valores',
      'docs.how.thMean': 'Significado',
      'docs.how.row1Mean': '<code>1</code> = límite al 80% activo; <code>0</code> = desactivado.',
      'docs.how.row2Mean': 'Controla la Carga inteligente cuando el límite al 80% está desactivado.',
      'docs.how.sub': 'Restauración en 24h y salvaguardas',
      'docs.how.li1': '<strong>Programación del límite:</strong> Al iniciar TopUp se programa una tarea única de <code>WorkManager</code> (<code>ResetChargeLimitWorker</code>) con un retardo de 24 horas para restaurar tus valores previos. Si el móvil está cargando al cumplirse el tiempo, espera a que desconectes el cargador (mediante <code>PowerDisconnectedReceiver</code> y una comprobación periódica de respaldo) antes de restaurar el 80% y mostrar una notificación de aviso.',
      'docs.how.li2': '<strong>Sincronización interna y detección de cambios manuales:</strong> Usa la pantalla integrada <strong>Optimización de la carga</strong> de TopUp Battery para que el estado esté siempre sincronizado sin necesitar Shizuku activo. Cuando Shizuku está activo (o en compilaciones compatibles), un <code>ContentObserver</code> y un disparador de <code>JobScheduler</code> (<code>SettingsChangeJobService</code>) detectan también cambios manuales en Ajustes del sistema, cancelan el temporizador y te avisan.',
      'docs.setup.title': 'Configuración y permisos',
      'docs.setup.p1': 'Modificar <code>Settings.Secure</code> requiere <code>android.permission.WRITE_SECURE_SETTINGS</code>. Android no permite solicitar este permiso mediante un diálogo normal, así que debe concederse una sola vez:',
      'docs.setup.opt1': 'Opción 1: Shizuku (sin PC)',
      'docs.setup.opt1.li1': 'Instala e inicia <strong>Shizuku</strong> en tu Pixel.',
      'docs.setup.opt1.li2': 'Abre TopUp Battery, acepta el aviso de bienvenida y pulsa <strong>Conceder con Shizuku</strong>.',
      'docs.setup.opt1.li3': 'Una vez concedido, no hace falta mantener Shizuku ejecutándose en el día a día —solo si quieres que TopUp Battery lea cambios manuales hechos desde Ajustes del sistema.',
      'docs.setup.opt2': 'Opción 2: ADB (desde PC)',
      'docs.setup.opt2.li1': 'Activa la <strong>Depuración USB</strong> o la <strong>Depuración inalámbrica</strong> en Opciones de desarrollador.',
      'docs.setup.opt2.li2': 'Ejecuta:',
      'docs.setup.revoke': 'Para revocar el permiso en cualquier momento:',
      'docs.setup.optTitle': 'Permisos opcionales',
      'docs.setup.optLi': '<code>POST_NOTIFICATIONS</code>: Muestra la notificación con la cuenta atrás de 24 horas y el botón <strong>Detener TopUp</strong>, avisa cuando se restaura el límite al 80% y alerta ante cambios externos.',
      'docs.features.title': 'Características',
      'docs.features.li1': '<strong>Pantalla integrada de Optimización de la carga:</strong> Replica los ajustes de batería de Pixel (accesible desde la tarjeta <strong>Optimización de la carga</strong>) para cambiar entre <em>Limitar al 80%</em>, <em>Carga inteligente</em> y <em>Desactivado</em> dentro de la app.',
      'docs.features.li2': '<strong>Carga inteligente en TopUp:</strong> Elige dentro de <strong>Optimización de la carga</strong> si la Carga inteligente sigue activa durante TopUp (24h) o si se desactiva para cargar directo al 100%.',
      'docs.features.li3': '<strong>Mosaico en Ajustes Rápidos:</strong> Tras conceder permisos, añade el mosaico <em>TopUp</em> desde la app (la tarjeta de configuración se oculta automáticamente al añadirlo) o desde el editor de Ajustes Rápidos para iniciar o detener TopUp desde cualquier pantalla.',
      'docs.features.li4': '<strong>Diagnóstico:</strong> En <em>La parte aburrida &rarr; Permisos y sistema</em>, usa <strong>Copiar info de diagnóstico</strong> para copiar al portapapeles los datos del dispositivo, Android, permisos y valores crudos de batería.',
      'docs.features.li5': '<strong>Idioma por aplicación:</strong> Soporta inglés (base) y español mediante el selector de idioma por app de Android.',
      'docs.trouble.title': 'Solución de problemas',
      'docs.trouble.li1': '<strong>Aparece "Límite al 80% desactivado":</strong> TopUp Battery solo habilita TopUp (24h) cuando <strong>Limitar al 80%</strong> está activo. Pulsa <strong>Abrir optimización de la carga</strong> (o la tarjeta correspondiente) para activar <strong>Limitar al 80%</strong> dentro de la app.',
      'docs.trouble.li2': '<strong>Vuelve a salir la pantalla de bienvenida:</strong> Si se revoca <code>WRITE_SECURE_SETTINGS</code>, TopUp Battery lo detecta al abrir/volver, limpia cualquier temporizador activo y vuelve a mostrar la bienvenida.',
      'docs.trouble.li3': '<strong>Futuras actualizaciones de Android:</strong> Al depender de claves internas del sistema, una futura actualización de Android por parte de Google podría cambiar o restringir su comportamiento.',

      // Privacy page
      'privacy.h1': 'Política de privacidad',
      'privacy.updated': '<strong>Última actualización:</strong> diciembre de 2026',
      'privacy.intro': 'TopUp Battery («la App») es una utilidad independiente de código abierto para dispositivos Google Pixel. Tu privacidad es un pilar fundamental de su diseño.',
      'privacy.s1.title': '1. Recopilación de datos',
      'privacy.s1.p': 'TopUp Battery <strong>no recopila, almacena, transmite ni comparte</strong> ningún dato personal, analítica de uso, informes de fallos, identificadores del dispositivo ni telemetría.',
      'privacy.s1.li1': 'La App <strong>no</strong> incluye SDKs de terceros para analíticas, publicidad o rastreo.',
      'privacy.s1.li2': 'La App <strong>no</strong> pide el permiso <code>INTERNET</code> y <strong>no realiza conexiones de red</strong> por sí misma.',
      'privacy.s2.title': '2. Almacenamiento local',
      'privacy.s2.p1': 'Todo el estado de la aplicación se guarda estrictamente en local mediante <code>SharedPreferences</code> de Android (<code>charge_limit_prefs</code>), incluyendo:',
      'privacy.s2.li1': 'La hora límite de las 24 horas del modo TopUp al 100% activo (si hay alguno).',
      'privacy.s2.li2': 'Tu estado previo de optimización de batería para poder restaurarlo automáticamente.',
      'privacy.s2.li3': 'Preferencias de usuario (como mantener la Carga inteligente durante TopUp, estado del mosaico y aceptación de la bienvenida).',
      'privacy.s2.p2': 'Estos datos nunca salen de tu dispositivo y se eliminan si borras los datos de la App o la desinstalas.',
      'privacy.s3.title': '3. Permisos utilizados',
      'privacy.s3.li1': '<strong><code>WRITE_SECURE_SETTINGS</code></strong> <em>(obligatorio)</em>: Se usa únicamente para leer y actualizar los ajustes nativos de optimización de carga (<code>charge_optimization_mode</code> y <code>adaptive_charging_enabled</code>) entre el límite al 80% y la carga temporal al 100%.',
      'privacy.s3.li2': '<strong><code>POST_NOTIFICATIONS</code></strong> <em>(opcional)</em>: Se usa únicamente para mostrar la notificación con la cuenta atrás de 24 horas, avisarte cuando se restaura el límite al 80% y alertarte si los ajustes de batería del sistema cambian manualmente mientras el temporizador está activo.',
      'privacy.s3.li3': '<strong>Shizuku</strong> <em>(opcional, configuración inicial)</em>: Se usa solo si eliges conceder <code>WRITE_SECURE_SETTINGS</code> directamente en el móvil sin PC.',
      'privacy.s4.title': '4. Información de diagnóstico',
      'privacy.s4.p': 'El diálogo <strong>Permisos y sistema</strong> incluye el botón <strong>Copiar info de diagnóstico</strong>. Al pulsarlo, copia datos técnicos del dispositivo y de la app (modelo, versión de Android, parche de seguridad, estado de permisos y valores de batería) a tu portapapeles local. No se envía nada automáticamente; solo se comparte si decides pegarlo (por ejemplo, al abrir un issue en GitHub).',
      'privacy.s5.title': '5. Enlaces externos',
      'privacy.s5.p': 'La App contiene enlaces a páginas web externas (como el repositorio en GitHub, la licencia y esta política de privacidad). Al abrirlos sales de la App hacia el navegador de tu dispositivo, sujeto a sus propias prácticas de privacidad.',
      'privacy.s6.title': '6. Cambios en esta política',
      'privacy.s6.p': 'Cualquier actualización de esta Política de privacidad se publicará en este mismo archivo del repositorio del proyecto.',

      // License page
      'license.h1': 'Licencia',
      'license.intro': '<strong>TopUp Battery</strong> cuenta con licencia dual:',
      'license.li1': '<strong>Código abierto (GPLv3):</strong> Puedes usarla, modificarla y distribuirla libremente bajo los términos de la <a href="https://www.gnu.org/licenses/gpl-3.0.html" target="_blank" rel="noopener noreferrer">GNU General Public License v3.0</a>.',
      'license.li2': '<strong>Licencia comercial:</strong> Disponible para personas o empresas que quieran usar, modificar o distribuir este software en productos propietarios o de código cerrado sin las obligaciones de la GPLv3. <a href="https://forms.gle/hoSsW4EHcDJ98jiq7" target="_blank" rel="noopener noreferrer">Solicitar licencia comercial</a>.',
      'license.fullTitle': 'Texto completo de la licencia GPLv3',
      'license.fullNote': 'Licenciado bajo la <strong>GNU General Public License v3.0 (GPLv3)</strong>. Puedes consultar el texto completo en el archivo <code>LICENSE</code> del repositorio o en <a href="https://www.gnu.org/licenses/gpl-3.0.txt" target="_blank" rel="noopener noreferrer">gnu.org/licenses/gpl-3.0.txt</a>.'
    }
  };

  let currentLang = detectInitialLang();
  window.TOPUP_LANG = currentLang;

  const updateLinks = (lang, includeParam) => {
    document.querySelectorAll('a[href]').forEach((a) => {
      const raw = a.getAttribute('href');
      if (!raw || raw.startsWith('#') || raw.startsWith('http') || raw.startsWith('mailto:') || raw.startsWith('obtainium:')) return;
      const [pathAndQuery, hash] = raw.split('#');
      if (!pathAndQuery.endsWith('.html')) return;
      const base = pathAndQuery.split('?')[0];
      const nextHref = includeParam
        ? `${base}?lang=${lang}${hash ? `#${hash}` : ''}`
        : `${base}${hash ? `#${hash}` : ''}`;
      a.setAttribute('href', nextHref);
    });
  };

  const applyTranslations = (lang) => {
    const dict = TRANSLATIONS[lang] || TRANSLATIONS.en;
    document.documentElement.lang = lang;
    window.TOPUP_LANG = lang;

    const titleKey = document.body?.dataset?.i18nTitle;
    if (titleKey && dict[titleKey]) {
      document.title = dict[titleKey];
    }

    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (dict[key] !== undefined) el.textContent = dict[key];
    });

    document.querySelectorAll('[data-i18n-html]').forEach((el) => {
      const key = el.getAttribute('data-i18n-html');
      if (dict[key] !== undefined) el.innerHTML = dict[key];
    });

    const toggleBtn = document.getElementById('langToggle');
    if (toggleBtn) {
      toggleBtn.textContent = lang === 'es' ? 'EN' : 'ES';
      const label = lang === 'es' ? 'Switch to English' : 'Cambiar a español';
      toggleBtn.setAttribute('aria-label', label);
      toggleBtn.setAttribute('title', label);
    }

    const copyBtn = document.getElementById('copyBtn');
    if (copyBtn) {
      copyBtn.dataset.copyText = dict['index.setup.copy'];
      copyBtn.dataset.copiedText = dict['index.setup.copied'];
    }

    const shouldPropagate = Boolean(getUrlLang() || getStoredLang());
    updateLinks(lang, shouldPropagate);
  };

  document.addEventListener('DOMContentLoaded', () => {
    const style = document.createElement('style');
    style.textContent = `
      .lang-toggle {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        height: 34px;
        min-width: 34px;
        padding: 0 8px;
        border: none;
        border-radius: 10px;
        background: transparent;
        color: var(--text-muted);
        font-family: inherit;
        font-size: 0.78rem;
        font-weight: 700;
        letter-spacing: 0.04em;
        cursor: pointer;
        transition: background-color 0.15s ease, color 0.15s ease;
        flex-shrink: 0;
      }
      .lang-toggle:hover {
        background: var(--surface-alt);
        color: var(--text);
      }
      .i18n-fade {
        transition: opacity 0.14s ease;
      }
      html.i18n-fading .i18n-fade {
        opacity: 0;
      }
      @media (prefers-reduced-motion: reduce) {
        .i18n-fade {
          transition: none;
        }
      }
    `;
    document.head.appendChild(style);

    document
      .querySelectorAll('[data-i18n], [data-i18n-html]')
      .forEach((el) => {
        if (
          !el.classList.contains('inline-scroll-tooltip') &&
          !el.classList.contains('store-note') &&
          !el.classList.contains('card-tooltip')
        ) {
          el.classList.add('i18n-fade');
        }
      });

    let langSwitchTimer = null;

    const topbar = document.querySelector('.topbar');
    if (topbar) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.id = 'langToggle';
      btn.className = 'lang-toggle';
      btn.addEventListener('click', () => {
        currentLang = currentLang === 'es' ? 'en' : 'es';
        try {
          localStorage.setItem(STORAGE_KEY, currentLang);
        } catch (_) { }
        try {
          const url = new URL(window.location.href);
          url.searchParams.set('lang', currentLang);
          window.history.replaceState(null, '', url.toString());
        } catch (_) { }

        const reduceMotion =
          window.matchMedia &&
          window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        if (reduceMotion) {
          applyTranslations(currentLang);
          return;
        }

        clearTimeout(langSwitchTimer);
        document.documentElement.classList.add('i18n-fading');
        langSwitchTimer = setTimeout(() => {
          applyTranslations(currentLang);
          requestAnimationFrame(() => {
            document.documentElement.classList.remove('i18n-fading');
          });
        }, 120);
      });

      const insertBeforeEl =
        topbar.querySelector('.theme-toggle') || topbar.querySelector('.nav-toggle');
      if (insertBeforeEl) {
        topbar.insertBefore(btn, insertBeforeEl);
      } else {
        topbar.appendChild(btn);
      }
    }

    applyTranslations(currentLang);
  });
})();
