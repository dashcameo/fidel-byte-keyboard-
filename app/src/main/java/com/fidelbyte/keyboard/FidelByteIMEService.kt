<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<meta name="theme-color" content="#0D0F14" />
<meta name="apple-mobile-web-app-capable" content="yes" />
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
<meta name="apple-mobile-web-app-title" content="FidelByte" />
<title>FidelByte PWA Keyboard</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=Noto+Sans+Ethiopic:wght@400;600;700;800&family=Noto+Serif+Ethiopic:wght@400;600;700&display=swap" rel="stylesheet">
<style>
  :root {
    --bg-app: #090A0E;
    --bg-panel: #12141C;
    --bg-kb: #0D0F14;
    --key-bg: #1E222D;
    --key-fn: #232834;
    --key-border: #2F3749;
    --key-text: #FFFFFF;
    --key-sub: #FACC15;
    --accent: #FACC15;
    --accent-dark: #0D0F14;
    --text-main: #F8FAFC;
    --text-muted: #94A3B8;
    --font-geez: 'Noto Sans Ethiopic', sans-serif;
  }

  * {
    box-sizing: border-box;
    -webkit-tap-highlight-color: transparent;
    user-select: none;
  }

  html, body {
    margin: 0;
    padding: 0;
    height: 100%;
    background: var(--bg-app);
    color: var(--text-main);
    font-family: 'Inter', var(--font-geez), system-ui, -apple-system, sans-serif;
    overflow: hidden;
  }

  /* Intro Splash Screen */
  #fb-splash {
    position: fixed;
    inset: 0;
    z-index: 9999;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    background: radial-gradient(circle at center, #181c26 0%, #0b0d12 100%);
    transition: opacity 0.45s cubic-bezier(0.22, 1, 0.36, 1), visibility 0.45s;
  }

  #fb-splash.fb-hide {
    opacity: 0;
    visibility: hidden;
    pointer-events: none;
  }

  .fb-splash-badge {
    width: 96px;
    height: 96px;
    border-radius: 26px;
    background: linear-gradient(145deg, #fde047, #eab308);
    color: #111318;
    display: flex;
    align-items: center;
    justify-content: center;
    font-family: 'Noto Sans Ethiopic', sans-serif;
    font-size: 50px;
    font-weight: 800;
    box-shadow: 0 18px 40px rgba(250, 204, 21, 0.28), inset 0 2px 4px rgba(255, 255, 255, 0.55);
    animation: fbPopIn 0.65s cubic-bezier(0.16, 1, 0.3, 1) forwards;
  }

  .fb-splash-title {
    margin-top: 18px;
    font-size: 24px;
    font-weight: 700;
    letter-spacing: -0.02em;
    color: #f8fafc;
    opacity: 0;
    transform: translateY(8px);
    animation: fbSlideUp 0.5s ease-out 0.2s forwards;
  }

  .fb-splash-sub {
    margin-top: 6px;
    font-size: 13px;
    color: #94a3b8;
    opacity: 0;
    animation: fbSlideUp 0.5s ease-out 0.35s forwards;
  }

  @keyframes fbPopIn {
    0%   { transform: scale(0.72) rotate(-6deg); opacity: 0; }
    70%  { transform: scale(1.05) rotate(1deg); opacity: 1; }
    100% { transform: scale(1) rotate(0deg); opacity: 1; }
  }

  @keyframes fbSlideUp {
    to   { opacity: 1; transform: translateY(0); }
  }

  /* App Shell */
  .app-shell {
    display: flex;
    flex-direction: column;
    height: 100dvh;
    max-width: 540px;
    margin: 0 auto;
    padding: 10px 10px 12px;
    gap: 10px;
  }

  .top-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    background: var(--bg-panel);
    border: 1px solid #222736;
    border-radius: 16px;
    padding: 8px 10px;
    gap: 8px;
  }

  .brand-group {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .brand-badge {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    background: linear-gradient(145deg, #fde047, #eab308);
    color: #111318;
    font-family: 'Noto Sans Ethiopic', sans-serif;
    font-weight: 800;
    font-size: 17px;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .brand-name {
    font-weight: 700;
    font-size: 15px;
    letter-spacing: -0.01em;
  }

  .header-pills {
    display: flex;
    align-items: center;
    gap: 6px;
  }

  .status-pill {
    font-size: 11px;
    color: var(--accent);
    background: rgba(250, 204, 21, 0.1);
    border: 1px solid rgba(250, 204, 21, 0.35);
    border-radius: 999px;
    padding: 4px 9px;
    text-align: center;
    line-height: 1.2;
  }

  .char-count {
    font-size: 11px;
    color: var(--text-muted);
    line-height: 1.15;
  }

  .hdr-btn {
    background: #1C202B;
    color: var(--text-main);
    border: 1px solid #2D3446;
    border-radius: 10px;
    padding: 6px 10px;
    font-size: 12px;
    font-weight: 600;
    cursor: pointer;
  }

  .hdr-btn:active {
    transform: scale(0.96);
  }

  /* Editor Box */
  .editor-wrap {
    flex: 1;
    display: flex;
    flex-direction: column;
    background: #141720;
    border: 1px solid #232938;
    border-radius: 18px;
    padding: 14px;
    min-height: 110px;
  }

  #editor {
    width: 100%;
    height: 100%;
    background: transparent;
    border: none;
    outline: none;
    resize: none;
    color: #FFFFFF;
    font-family: 'Inter', var(--font-geez), sans-serif;
    font-size: 20px;
    line-height: 1.5;
    user-select: text;
  }

  #editor::placeholder {
    color: #64748B;
  }

  /* Keyboard Shell */
  .kb-shell {
    background: var(--bg-kb);
    border: 1px solid #222836;
    border-radius: 22px;
    padding: 7px 6px 8px;
    display: flex;
    flex-direction: column;
    gap: 6px;
    position: relative;
  }

  .kb-no-borders .key,
  .kb-no-borders .tool-btn,
  .kb-no-borders .mode-pill,
  .kb-no-borders .fidel-chip {
    border-color: transparent !important;
  }

  /* Top Strip */
  .top-strip {
    height: 40px;
    display: flex;
    align-items: center;
    gap: 4px;
  }

  .tool-btn {
    flex: 1;
    height: 34px;
    background: #181C26;
    border: 1px solid #2B3344;
    border-radius: 9px;
    color: #E2E8F0;
    font-size: 15px;
    font-weight: 600;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
  }

  .tool-btn.active {
    border-color: var(--accent);
    color: var(--accent);
  }

  .mode-pill {
    height: 32px;
    padding: 0 9px;
    background: #181C26;
    border: 1px solid #2B3344;
    border-radius: 9px;
    color: #CBD5E1;
    font-family: var(--font-geez);
    font-size: 12px;
    font-weight: 700;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    white-space: nowrap;
  }

  .mode-pill.selected {
    background: var(--accent);
    border-color: #FDE047;
    color: var(--accent-dark);
  }

  .circle-btn {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    background: #232834;
    border: 1px solid #384155;
    color: var(--accent);
    font-weight: 700;
    font-size: 14px;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    flex-shrink: 0;
  }

  /* 3-Slot Gboard Prediction Bar */
  .pred-bar {
    width: 100%;
    height: 38px;
    display: flex;
    align-items: center;
  }

  .pred-nav {
    width: 38px;
    height: 36px;
    display: flex;
    align-items: center;
    justify-content: center;
    color: #E2E8F0;
    font-size: 16px;
    font-weight: 600;
    cursor: pointer;
    border-radius: 8px;
  }

  .pred-slot {
    flex: 1;
    height: 34px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-family: 'Inter', var(--font-geez), sans-serif;
    font-size: 15px;
    font-weight: 400;
    color: #F1F5F9;
    cursor: pointer;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    padding: 0 6px;
  }

  .pred-slot:active, .pred-nav:active {
    background: rgba(255,255,255,0.06);
    border-radius: 8px;
  }

  .pred-div {
    width: 1px;
    height: 20px;
    background: #334155;
  }

  /* Inline 3-Column Extended Prediction Drawer */
  .more-preds-drawer {
    background: #151822;
    border: 1px solid #2A3142;
    border-radius: 12px;
    padding: 8px;
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 6px;
    max-height: 150px;
    overflow-y: auto;
  }

  .more-pred-item {
    background: #1E222D;
    border: 1px solid #2F3749;
    border-radius: 8px;
    padding: 7px 6px;
    text-align: center;
    font-size: 14px;
    font-weight: 400;
    color: #F8FAFC;
    cursor: pointer;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  /* Fidel / Homophone Strip */
  .fidel-strip-wrap {
    display: flex;
    align-items: center;
    width: 100%;
    gap: 4px;
  }

  .fidel-scroll {
    flex: 1;
    display: flex;
    align-items: center;
    gap: 4px;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .fidel-scroll::-webkit-scrollbar {
    display: none;
  }

  .fidel-chip {
    height: 33px;
    padding: 0 10px;
    background: #1E232F;
    border: 1px solid #313A4D;
    border-radius: 9px;
    color: #FFFFFF;
    font-family: var(--font-geez);
    font-size: 16px;
    font-weight: 700;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    flex-shrink: 0;
  }

  .fidel-chip.selected {
    background: var(--accent);
    border-color: #FDE047;
    color: var(--accent-dark);
  }

  .house-label {
    font-family: var(--font-geez);
    font-size: 11px;
    font-weight: 700;
    color: var(--accent);
    padding: 0 4px;
    white-space: nowrap;
    flex-shrink: 0;
  }

  /* Key Rows */
  .kb-rows {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .kb-row {
    display: flex;
    justify-content: center;
    gap: 4px;
  }

  .kb-row.pad-mid {
    padding: 0 14px;
  }

  .kb-row.pad-bot {
    padding: 0 18px 0 4px;
  }

  .key {
    flex: 1;
    height: 46px;
    background: var(--key-bg);
    border: 1px solid var(--key-border);
    border-radius: 8px;
    color: var(--key-text);
    font-family: 'Inter', var(--font-geez), sans-serif;
    font-size: 19px;
    font-weight: 700;
    display: flex;
    align-items: center;
    justify-content: center;
    position: relative;
    cursor: pointer;
    transition: transform 0.05s ease, background 0.1s ease;
  }

  .key:active {
    transform: scale(0.95);
    background: #2C3344;
  }

  .key.fn {
    background: var(--key-fn);
    border-color: #363E52;
    font-size: 14px;
  }

  .key.active-family {
    background: #252A38;
    border-color: #64748B;
  }

  .key.shift-on {
    background: var(--accent);
    border-color: #FDE047;
    color: var(--accent-dark);
  }

  .key-badge {
    position: absolute;
    top: 2px;
    right: 4px;
    font-family: var(--font-geez);
    font-size: 8.5px;
    font-weight: 700;
    color: var(--key-sub);
    line-height: 1;
  }

  /* Key Preview Bubble */
  #key-preview {
    position: fixed;
    z-index: 500;
    background: #262C3A;
    border: 1.5px solid var(--accent);
    color: #FFFFFF;
    font-family: 'Inter', var(--font-geez), sans-serif;
    font-size: 24px;
    font-weight: 800;
    padding: 6px 14px;
    border-radius: 10px;
    pointer-events: none;
    display: none;
    box-shadow: 0 8px 20px rgba(0,0,0,0.45);
  }

  /* Inline Drawers (Emoji, Typography, Themes, Settings) */
  .drawer-panel {
    background: #13161F;
    border: 1px solid #2A3244;
    border-radius: 14px;
    padding: 10px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    max-height: 280px;
    overflow-y: auto;
  }

  .drawer-hdr {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .drawer-title {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 12px;
    font-weight: 800;
    letter-spacing: 0.04em;
    color: #F8FAFC;
  }

  .gold-dot {
    width: 9px;
    height: 9px;
    border-radius: 50%;
    background: var(--accent);
  }

  .done-btn {
    background: var(--accent);
    color: var(--accent-dark);
    border: none;
    border-radius: 999px;
    padding: 5px 14px;
    font-size: 12px;
    font-weight: 700;
    cursor: pointer;
  }

  .emoji-search-row {
    display: flex;
    gap: 6px;
  }

  .emoji-search-input {
    flex: 1;
    background: #1D212B;
    border: 1px solid #333B4E;
    border-radius: 10px;
    padding: 7px 10px;
    color: #FFFFFF;
    font-size: 13px;
    outline: none;
    user-select: text;
  }

  .emoji-grid {
    display: grid;
    grid-template-columns: repeat(8, 1fr);
    gap: 4px;
  }

  .emoji-cell {
    height: 36px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 20px;
    border-radius: 8px;
    cursor: pointer;
  }

  .emoji-cell:active {
    background: #232834;
  }

  .option-card {
    background: #181C26;
    border: 1px solid #2E3648;
    border-radius: 12px;
    padding: 10px 12px;
    cursor: pointer;
  }

  .option-card.active {
    background: #242010;
    border: 1.5px solid var(--accent);
  }

  .theme-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 8px;
  }

  .setting-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    background: #181C26;
    border: 1px solid #2A3244;
    border-radius: 10px;
    padding: 9px 12px;
  }

  .switch {
    position: relative;
    width: 42px;
    height: 24px;
  }

  .switch input {
    opacity: 0;
    width: 0;
    height: 0;
  }

  .slider {
    position: absolute;
    inset: 0;
    background: #2E3648;
    border-radius: 999px;
    transition: 0.2s;
    cursor: pointer;
  }

  .slider:before {
    content: "";
    position: absolute;
    width: 18px;
    height: 18px;
    left: 3px;
    bottom: 3px;
    background: #0D0F14;
    border-radius: 50%;
    transition: 0.2s;
  }

  input:checked + .slider {
    background: var(--accent);
  }

  input:checked + .slider:before {
    transform: translateX(18px);
  }
</style>
</head>
<body>

<!-- Intro Splash Screen -->
<div id="fb-splash" aria-hidden="true">
  <div class="fb-splash-badge">ፊ</div>
  <div class="fb-splash-title">FidelByte</div>
  <div class="fb-splash-sub">አማርኛ • English</div>
</div>

<div id="key-preview"></div>

<div class="app-shell">
  <div class="top-header">
    <div class="brand-group">
      <div class="brand-badge">ፊ</div>
      <div class="brand-name">FidelByte</div>
    </div>
    <div class="header-pills">
      <div class="status-pill">Key: ↵ Enter<br>(Auto)</div>
      <div class="char-count" id="charCount">0<br>chars</div>
      <button class="hdr-btn" id="copyBtn">Copy</button>
      <button class="hdr-btn" id="clearBtn">Clear</button>
    </div>
  </div>

  <div class="editor-wrap">
    <textarea id="editor" placeholder="እዚህ ይጻፉ / Type here in Amharic or English..."></textarea>
  </div>

  <div class="kb-shell" id="kbShell">
    <div class="top-strip" id="topStrip"></div>
    <div id="drawerSlot"></div>
    <div class="kb-rows" id="kbRows"></div>
  </div>
</div>

<script>
// 1. Intro Splash Screen Reveal
window.addEventListener('DOMContentLoaded', () => {
  const splash = document.getElementById('fb-splash');
  if (splash) {
    setTimeout(() => {
      splash.classList.add('fb-hide');
      setTimeout(() => splash.remove(), 500);
    }, 1150);
  }
});

// 2. Dynamic PWA Icons ('any' + 'maskable') & Manifest
(function setupPwaManifest() {
  function makeIcon(size, maskable) {
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    const ctx = c.getContext('2d');
    const g = ctx.createLinearGradient(0, 0, size, size);
    g.addColorStop(0, '#fde047');
    g.addColorStop(1, '#eab308');
    ctx.fillStyle = g;
    if (maskable) {
      ctx.fillRect(0, 0, size, size);
    } else {
      ctx.beginPath();
      ctx.roundRect(0, 0, size, size, size * 0.22);
      ctx.fill();
    }
    ctx.fillStyle = '#111318';
    ctx.font = `800 ${Math.round(size * (maskable ? 0.44 : 0.56))}px "Noto Sans Ethiopic", sans-serif`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText('ፊ', size / 2, size * 0.53);
    return c.toDataURL('image/png');
  }

  const icon192 = makeIcon(192, false);
  const icon512 = makeIcon(512, false);
  const iconMask = makeIcon(512, true);

  const fav = document.createElement('link');
  fav.rel = 'icon';
  fav.href = icon192;
  document.head.appendChild(fav);

  const apple = document.createElement('link');
  apple.rel = 'apple-touch-icon';
  apple.href = icon192;
  document.head.appendChild(apple);

  const manifest = {
    name: 'FidelByte Keyboard',
    short_name: 'FidelByte',
    description: 'Bilingual Amharic & English Virtual Keyboard',
    start_url: './',
    display: 'standalone',
    background_color: '#090A0E',
    theme_color: '#0D0F14',
    icons: [
      { src: icon192, sizes: '192x192', type: 'image/png', purpose: 'any' },
      { src: icon512, sizes: '512x512', type: 'image/png', purpose: 'any' },
      { src: iconMask, sizes: '512x512', type: 'image/png', purpose: 'maskable' }
    ]
  };
  const blob = new Blob([JSON.stringify(manifest)], { type: 'application/manifest+json' });
  const link = document.createElement('link');
  link.rel = 'manifest';
  link.href = URL.createObjectURL(blob);
  document.head.appendChild(link);
})();

// 3. Keyboard Data & Lexicon
const FIDEL_FAMILIES = {
  "ሀ": ["ሀ", "ሁ", "ሂ", "ሃ", "ሄ", "ህ", "ሆ", "ኋ"],
  "ሐ": ["ሐ", "ሑ", "ሒ", "ሓ", "ሔ", "ሕ", "ሖ", "ሗ"],
  "ኀ": ["ኀ", "ኁ", "ኂ", "ኃ", "ኄ", "ኅ", "ኆ", "ኋ"],
  "ለ": ["ለ", "ሉ", "ሊ", "ላ", "ሌ", "ል", "ሎ", "ሏ"],
  "መ": ["መ", "ሙ", "ሚ", "ማ", "ሜ", "ም", "ሞ", "ሟ"],
  "ረ": ["ረ", "ሩ", "ሪ", "ራ", "ሬ", "ር", "ሮ", "ሯ"],
  "ሰ": ["ሰ", "ሱ", "ሲ", "ሳ", "ሴ", "ስ", "ሶ", "ሷ"],
  "ሠ": ["ሠ", "ሡ", "ሢ", "ሣ", "ሤ", "ሥ", "ሦ", "ሧ"],
  "ሸ": ["ሸ", "ሹ", "ሺ", "ሻ", "ሼ", "ሽ", "ሾ", "ሿ"],
  "ቀ": ["ቀ", "ቁ", "ቂ", "ቃ", "ቄ", "ቅ", "ቆ", "ቋ"],
  "በ": ["በ", "ቡ", "ቢ", "ባ", "ቤ", "ብ", "ቦ", "ቧ"],
  "ቨ": ["ቨ", "ቩ", "ቪ", "ቫ", "ቬ", "ቭ", "ቮ", "ቯ"],
  "ተ": ["ተ", "ቱ", "ቲ", "ታ", "ቴ", "ት", "ቶ", "ቷ"],
  "ቸ": ["ቸ", "ቹ", "ቺ", "ቻ", "ቼ", "ች", "ቾ", "ቿ"],
  "ነ": ["ነ", "ኑ", "ኒ", "ና", "ኔ", "ን", "ኖ", "ኗ"],
  "ኘ": ["ኘ", "ኙ", "ኚ", "ኛ", "ኜ", "ኝ", "ኞ", "ኟ"],
  "አ": ["አ", "ኡ", "ኢ", "ኣ", "ኤ", "እ", "ኦ", "ኧ"],
  "ዐ": ["ዐ", "ዑ", "ዒ", "ዓ", "ዔ", "ዕ", "ዖ", "ኧ"],
  "ከ": ["ከ", "ኩ", "ኪ", "ካ", "ኬ", "ክ", "ኮ", "ኳ"],
  "ኸ": ["ኸ", "ኹ", "ኺ", "ኻ", "ኼ", "ኽ", "ኾ", "ዃ"],
  "ወ": ["ወ", "ዉ", "ዊ", "ዋ", "ዌ", "ው", "ዎ", "ዋ"],
  "ዘ": ["ዘ", "ዙ", "ዚ", "ዛ", "ዜ", "ዝ", "ዞ", "ዟ"],
  "ዠ": ["ዠ", "ዡ", "ዢ", "ዣ", "ዤ", "ዥ", "ዦ", "ዧ"],
  "የ": ["የ", "ዩ", "ዪ", "ያ", "ዬ", "ይ", "ዮ", "ያ"],
  "ደ": ["ደ", "ዱ", "ዲ", "ዳ", "ዴ", "ድ", "ዶ", "ዷ"],
  "ጀ": ["ጀ", "ጁ", "ጂ", "ጃ", "ጄ", "ጅ", "ጆ", "ጇ"],
  "ገ": ["ገ", "ጉ", "ጊ", "ጋ", "ጌ", "ግ", "ጎ", "ጓ"],
  "ጠ": ["ጠ", "ጡ", "ጢ", "ጣ", "ጤ", "ጥ", "ጦ", "ጧ"],
  "ጨ": ["ጨ", "ጩ", "ጪ", "ጫ", "ጬ", "ጭ", "ጮ", "ጯ"],
  "ጰ": ["ጰ", "ጱ", "ጲ", "ጳ", "ጴ", "ጵ", "ጶ", "ጷ"],
  "ጸ": ["ጸ", "ጹ", "ጺ", "ጻ", "ጼ", "ጽ", "ጾ", "ጿ"],
  "ፀ": ["ፀ", "ፁ", "ፂ", "ፃ", "ፄ", "ፅ", "ፆ", "ጿ"],
  "ፈ": ["ፈ", "ፉ", "ፊ", "ፋ", "ፌ", "ፍ", "ፎ", "ፏ"],
  "ፐ": ["ፐ", "ፑ", "ፒ", "ፓ", "ፔ", "ፕ", "ፖ", "ፗ"]
};

const HOMOPHONES = {
  "ሀ": ["ሀ", "ሐ", "ኀ"],
  "ሰ": ["ሰ", "ሠ"],
  "በ": ["በ", "ቨ"],
  "አ": ["አ", "ዐ"],
  "ከ": ["ከ", "ኸ"],
  "ዘ": ["ዘ", "ዠ"],
  "ጠ": ["ጠ", "ጨ"],
  "ጸ": ["ጸ", "ፀ"]
};

const CORNER_BADGES = {
  "ሀ": "ሐ•ኀ",
  "ሰ": "ሥ",
  "በ": "ቭ",
  "አ": "ዕ",
  "ከ": "ኽ",
  "ዘ": "ዥ",
  "ጠ": "ጭ",
  "ጸ": "ፅ"
};

const AMHARIC_GRID = [
  ["ሀ", "ለ", "መ", "ረ", "ሰ", "ሸ", "ቀ", "በ", "ተ", "ቸ"],
  ["ነ", "ኘ", "አ", "ከ", "ወ", "ዘ", "የ", "ደ", "ጀ"],
  ["ገ", "ጠ", "ጰ", "ጸ", "ፈ", "ፐ"]
];

const ENGLISH_ROWS = [
  ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
  ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
  ["z", "x", "c", "v", "b", "n", "m"]
];

const SYMBOL_ROWS = [
  ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"],
  ["፩", "፪", "፫", "፬", "፭", "፮", "፯", "፰", "፱", "፲"],
  ["@", "#", "ብር", "፡", "።", "፣", "፤", "!", "?"]
];

const ENGLISH_WORDS = [
  "i","the","and","to","of","a","in","is","it","you","that","he","was","for","on","are","as","with","his","they",
  "at","be","this","have","from","or","one","had","by","word","but","not","what","all","were","we","when","your",
  "can","said","there","use","an","each","which","she","do","how","their","if","will","up","other","about","out",
  "many","then","them","these","so","some","her","would","make","like","him","into","time","has","look","two","more",
  "write","go","see","number","no","way","could","people","my","than","first","water","been","call","who","oil","its",
  "now","find","long","down","day","did","get","come","made","may","part","hello","elephant","ethiopia","addis",
  "adama","hawassa","bale","robe","fidelbyte","keyboard","amharic","english","mobile","message","please","thank",
  "thanks","morning","evening","night","today","tomorrow","yesterday","friend","family","work","business","market",
  "shoes","school","university","student","teacher","book","phone","app","website","update","version","build","share"
];

const AMHARIC_WORDS = [
  "ሰላም","ሀዋሳ","ህዝብ","ሀገር","ሀዋሳ","እንዴት","አመሰግናለሁ","እሺ","አዎ","አይ","መልካም","ኢትዮጵያ","አዲስ","አበባ","አዳማ","ሮቤ","ባሌ"
];

const EMOJI_DATA = [
  { g: "💀", k: "skull skeleton" }, { g: "🥺", k: "pleading cute" }, { g: "👻", k: "ghost" },
  { g: "😀", k: "smile happy" }, { g: "😃", k: "smiley joy" }, { g: "😄", k: "laugh happy" },
  { g: "😁", k: "grin" }, { g: "😅", k: "sweat laugh" }, { g: "😂", k: "joy tears laugh" },
  { g: "🤣", k: "rofl laugh" }, { g: "😊", k: "blush warm" }, { g: "😇", k: "angel" },
  { g: "🥰", k: "love hearts" }, { g: "😍", k: "heart eyes" }, { g: "🤩", k: "star excited" },
  { g: "😘", k: "kiss" }, { g: "🤔", k: "thinking" }, { g: "🤗", k: "hug" },
  { g: "👋", k: "wave hello" }, { g: "👍", k: "thumbs up ok" }, { g: "👏", k: "clap" },
  { g: "🙏", k: "pray thanks" }, { g: "🤝", k: "handshake" }, { g: "🌿", k: "herb leaf" },
  { g: "🌻", k: "sunflower adey" }, { g: "☕", k: "coffee buna" }, { g: "✈️", k: "airplane flight" },
  { g: "⚽", k: "soccer football" }, { g: "🔥", k: "fire" }, { g: "✨", k: "sparkles" },
  { g: "💛", k: "yellow heart" }, { g: "🇪🇹", k: "ethiopia flag" }
];

const THEMES = {
  "OLED Pitch": { app: "#090A0E", kb: "#0D0F14", key: "#1E222D", accent: "#FACC15" },
  "Axum Bronze": { app: "#120D0A", kb: "#1A130F", key: "#2A1F18", accent: "#F59E0B" },
  "Indigo Ink": { app: "#0B0E1A", kb: "#11162B", key: "#1D2542", accent: "#818CF8" },
  "Rift Sunset": { app: "#160B0D", kb: "#211114", key: "#331A1F", accent: "#FB7185" },
  "Sky Cloud": { app: "#E2E8F0", kb: "#CBD5E1", key: "#F8FAFC", accent: "#0284C7" },
  "Lavender Mist": { app: "#EDE9FE", kb: "#DDD6FE", key: "#F5F3FF", accent: "#7C3AED" },
  "Cyber Lime": { app: "#07120C", kb: "#0C1D14", key: "#152E21", accent: "#4ADE80" },
  "Parchment": { app: "#EFE6D5", kb: "#E4D7C1", key: "#FAF5EB", accent: "#B45309" }
};

const state = {
  isAmharic: true,
  isShift: false,
  isSymbols: false,
  isSadis: true,
  activeFamily: "ሀ",
  vowelOrder: 5,
  topMode: "toolbar", // toolbar | predictions | fidel
  drawer: "none",     // none | morePreds | emoji | fonts | themes | settings
  font: "Noto Sans Ethiopic",
  theme: "OLED Pitch",
  emojiQuery: "",
  settings: {
    sound: true,
    vibrate: true,
    preview: true,
    borders: true,
    autoCaps: true,
    doubleSpace: true
  }
};

const editor = document.getElementById("editor");
const charCount = document.getElementById("charCount");
const kbShell = document.getElementById("kbShell");
const topStrip = document.getElementById("topStrip");
const drawerSlot = document.getElementById("drawerSlot");
const kbRows = document.getElementById("kbRows");
const keyPreview = document.getElementById("key-preview");
let lastSpaceTime = 0;

function updateCharCount() {
  charCount.innerHTML = `${editor.value.length}<br>chars`;
}

editor.addEventListener("input", updateCharCount);

document.getElementById("copyBtn").onclick = () => {
  navigator.clipboard?.writeText(editor.value);
};

document.getElementById("clearBtn").onclick = () => {
  editor.value = "";
  updateCharCount();
};

function haptic() {
  if (state.settings.vibrate && navigator.vibrate) {
    navigator.vibrate(12);
  }
}

function showPreview(el, text) {
  if (!state.settings.preview) return;
  const r = el.getBoundingClientRect();
  keyPreview.textContent = text;
  keyPreview.style.display = "block";
  keyPreview.style.left = `${Math.max(8, r.left + r.width / 2 - keyPreview.offsetWidth / 2)}px`;
  keyPreview.style.top = `${r.top - keyPreview.offsetHeight - 8}px`;
  clearTimeout(showPreview._t);
  showPreview._t = setTimeout(() => { keyPreview.style.display = "none"; }, 220);
}

function insertText(str) {
  const start = editor.selectionStart ?? editor.value.length;
  const end = editor.selectionEnd ?? editor.value.length;
  editor.value = editor.value.slice(0, start) + str + editor.value.slice(end);
  const pos = start + str.length;
  editor.setSelectionRange(pos, pos);
  updateCharCount();
}

function deleteLast(count = 1) {
  const start = editor.selectionStart ?? editor.value.length;
  const end = editor.selectionEnd ?? editor.value.length;
  if (start !== end) {
    editor.value = editor.value.slice(0, start) + editor.value.slice(end);
    editor.setSelectionRange(start, start);
  } else if (start > 0) {
    const delStart = Math.max(0, start - count);
    editor.value = editor.value.slice(0, delStart) + editor.value.slice(start);
    editor.setSelectionRange(delStart, delStart);
  }
  updateCharCount();
}

function getPrefix() {
  const pos = editor.selectionStart ?? editor.value.length;
  const before = editor.value.slice(0, pos);
  const m = before.match(/([^\s.,!?።፣፤]+)$/);
  return m ? m[1] : "";
}

function getPredictions(limit = 9) {
  const prefix = getPrefix().toLowerCase();
  const pool = state.isAmharic && !state.isSymbols ? AMHARIC_WORDS : ENGLISH_WORDS;
  if (!prefix) {
    return (state.isAmharic && !state.isSymbols
      ? ["ሰላም", "ሀዋሳ", "ህዝብ", "ሀገር", "እንዴት", "መልካም", "ኢትዮጵያ", "አዲስ", "አበባ"]
      : ["i", "the", "and", "to", "in", "is", "you", "for", "with"]).slice(0, limit);
  }
  const matches = pool.filter(w => w.toLowerCase().startsWith(prefix));
  const rest = pool.filter(w => !matches.includes(w));
  return [...matches, ...rest].slice(0, limit);
}

function applyTheme() {
  const t = THEMES[state.theme] || THEMES["OLED Pitch"];
  const isLight = state.theme === "Sky Cloud" || state.theme === "Lavender Mist" || state.theme === "Parchment";
  document.documentElement.style.setProperty("--bg-app", t.app);
  document.documentElement.style.setProperty("--bg-kb", t.kb);
  document.documentElement.style.setProperty("--key-bg", t.key);
  document.documentElement.style.setProperty("--accent", t.accent);
  document.documentElement.style.setProperty("--key-text", isLight ? "#0F172A" : "#FFFFFF");
  document.documentElement.style.setProperty("--key-fn", isLight ? "#E2E8F0" : "#232834");
  document.documentElement.style.setProperty("--key-border", isLight ? "#CBD5E1" : "#2F3749");
  kbShell.classList.toggle("kb-no-borders", !state.settings.borders);
}

function renderTopStrip() {
  topStrip.innerHTML = "";

  if (state.topMode === "toolbar") {
    const items = [
      { label: "☺", active: state.drawer === "emoji", onClick: () => { state.drawer = state.drawer === "emoji" ? "none" : "emoji"; } },
      { label: "ፊ", active: state.drawer === "fonts", onClick: () => { state.drawer = state.drawer === "fonts" ? "none" : "fonts"; } }
    ];
    items.forEach(it => {
      const b = document.createElement("div");
      b.className = "tool-btn" + (it.active ? " active" : "");
      b.textContent = it.label;
      b.onclick = () => { haptic(); it.onClick(); render(); };
      topStrip.appendChild(b);
    });

    const p1 = document.createElement("div");
    p1.className = "mode-pill" + (!state.isSadis ? " selected" : "");
    p1.textContent = "ሀለመ";
    p1.onclick = () => { haptic(); state.isSadis = false; state.vowelOrder = 0; render(); };
    topStrip.appendChild(p1);

    const p2 = document.createElement("div");
    p2.className = "mode-pill" + (state.isSadis ? " selected" : "");
    p2.textContent = "ሳድስ";
    p2.onclick = () => { haptic(); state.isSadis = true; state.vowelOrder = 5; render(); };
    topStrip.appendChild(p2);

    const next = document.createElement("div");
    next.className = "circle-btn";
    next.textContent = ">";
    next.onclick = () => { haptic(); state.topMode = "predictions"; render(); };
    topStrip.appendChild(next);

    const rightTools = [
      { label: "🎨", active: state.drawer === "themes", onClick: () => { state.drawer = state.drawer === "themes" ? "none" : "themes"; } },
      { label: "⊞", active: false, onClick: () => { state.topMode = "fidel"; } },
      { label: "⚙", active: state.drawer === "settings", onClick: () => { state.drawer = state.drawer === "settings" ? "none" : "settings"; } }
    ];
    rightTools.forEach(it => {
      const b = document.createElement("div");
      b.className = "tool-btn" + (it.active ? " active" : "");
      b.textContent = it.label;
      b.onclick = () => { haptic(); it.onClick(); render(); };
      topStrip.appendChild(b);
    });
  } else if (state.topMode === "predictions") {
    const bar = document.createElement("div");
    bar.className = "pred-bar";

    const back = document.createElement("div");
    back.className = "pred-nav";
    back.textContent = "<";
    back.onclick = () => {
      haptic();
      state.topMode = "toolbar";
      if (state.drawer === "morePreds") state.drawer = "none";
      render();
    };
    bar.appendChild(back);

    const preds = getPredictions(3);
    preds.forEach((word, idx) => {
      const slot = document.createElement("div");
      slot.className = "pred-slot";
      slot.textContent = word;
      slot.onclick = () => {
        haptic();
        const pref = getPrefix();
        if (pref) deleteLast(pref.length);
        insertText(word + " ");
        state.drawer = "none";
        render();
      };
      bar.appendChild(slot);
      if (idx < 2) {
        const div = document.createElement("div");
        div.className = "pred-div";
        bar.appendChild(div);
      }
    });

    const more = document.createElement("div");
    more.className = "pred-nav";
    more.textContent = "•••";
    more.onclick = () => {
      haptic();
      state.drawer = state.drawer === "morePreds" ? "none" : "morePreds";
      render();
    };
    bar.appendChild(more);
    topStrip.appendChild(bar);
  } else if (state.topMode === "fidel") {
    const wrap = document.createElement("div");
    wrap.className = "fidel-strip-wrap";
    const sc = document.createElement("div");
    sc.className = "fidel-scroll";

    const base = Object.keys(HOMOPHONES).find(k => HOMOPHONES[k].includes(state.activeFamily));
    if (base) {
      HOMOPHONES[base].forEach(fam => {
        const c = document.createElement("div");
        c.className = "fidel-chip" + (fam === state.activeFamily ? " selected" : "");
        c.textContent = fam;
        c.onclick = () => {
          haptic();
          state.activeFamily = fam;
          const ch = (FIDEL_FAMILIES[fam] || [])[state.vowelOrder] || fam;
          deleteLast(1);
          insertText(ch);
          render();
        };
        sc.appendChild(c);
      });
      const lbl = document.createElement("div");
      lbl.className = "house-label";
      lbl.textContent = `${state.activeFamily} ቤት`;
      sc.appendChild(lbl);
    }

    (FIDEL_FAMILIES[state.activeFamily] || FIDEL_FAMILIES["ሀ"]).forEach((glyph, idx) => {
      const c = document.createElement("div");
      c.className = "fidel-chip" + (idx === state.vowelOrder ? " selected" : "");
      c.textContent = glyph;
      c.onclick = () => {
        haptic();
        state.vowelOrder = idx;
        deleteLast(1);
        insertText(glyph);
        render();
      };
      sc.appendChild(c);
    });

    wrap.appendChild(sc);

    const close = document.createElement("div");
    close.className = "circle-btn";
    close.style.color = "#F8FAFC";
    close.textContent = "×";
    close.onclick = () => { haptic(); state.topMode = "toolbar"; render(); };
    wrap.appendChild(close);
    topStrip.appendChild(wrap);
  }
}

function renderDrawer() {
  drawerSlot.innerHTML = "";
  if (state.drawer === "none") return;

  if (state.drawer === "morePreds") {
    const box = document.createElement("div");
    box.className = "more-preds-drawer";
    getPredictions(9).forEach(word => {
      const item = document.createElement("div");
      item.className = "more-pred-item";
      item.textContent = word;
      item.onclick = () => {
        haptic();
        const pref = getPrefix();
        if (pref) deleteLast(pref.length);
        insertText(word + " ");
        state.drawer = "none";
        render();
      };
      box.appendChild(item);
    });
    drawerSlot.appendChild(box);
    return;
  }

  const panel = document.createElement("div");
  panel.className = "drawer-panel";

  if (state.drawer === "emoji") {
    const row = document.createElement("div");
    row.className = "emoji-search-row";
    const inp = document.createElement("input");
    inp.className = "emoji-search-input";
    inp.placeholder = "Search emojis or flags (e.g. skull, ethiopia)";
    inp.value = state.emojiQuery;
    inp.oninput = (e) => { state.emojiQuery = e.target.value.toLowerCase(); renderEmojiGrid(grid); };
    const keysBtn = document.createElement("button");
    keysBtn.className = "done-btn";
    keysBtn.style.borderRadius = "10px";
    keysBtn.textContent = "⌨ Keys";
    keysBtn.onclick = () => { haptic(); state.drawer = "none"; render(); };
    row.appendChild(inp);
    row.appendChild(keysBtn);
    panel.appendChild(row);

    const grid = document.createElement("div");
    grid.className = "emoji-grid";
    renderEmojiGrid(grid);
    panel.appendChild(grid);
  } else if (state.drawer === "fonts") {
    panel.appendChild(makeDrawerHeader("TYPOGRAPHY ENGINE"));
    const fonts = [
      { name: "Noto Sans Ethiopic", tag: "Modern Sans", sample: "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ", css: "'Noto Sans Ethiopic', sans-serif" },
      { name: "Menbere Ethiopic", tag: "New Display", sample: "መንበረ ፊደል • አዲስ ዘመናዊ ቅርጽ", css: "'Noto Serif Ethiopic', serif" }
    ];
    fonts.forEach(f => {
      const card = document.createElement("div");
      card.className = "option-card" + (state.font === f.name ? " active" : "");
      card.innerHTML = `<div style="display:flex;justify-content:space-between;font-weight:700;font-size:14px;"><span>${f.name}</span><span style="color:var(--accent);font-size:11px;">${f.tag}</span></div><div style="margin-top:5px;color:#CBD5E1;font-family:${f.css};font-size:14px;">${f.sample}</div>`;
      card.onclick = () => {
        haptic();
        state.font = f.name;
        document.documentElement.style.setProperty("--font-geez", f.css);
        render();
      };
      panel.appendChild(card);
    });
  } else if (state.drawer === "themes") {
    panel.appendChild(makeDrawerHeader("CHROMATIC THEMES"));
    const tg = document.createElement("div");
    tg.className = "theme-grid";
    Object.keys(THEMES).forEach(name => {
      const card = document.createElement("div");
      card.className = "option-card" + (state.theme === name ? " active" : "");
      card.innerHTML = `<div style="display:flex;align-items:center;justify-content:space-between;font-weight:700;font-size:13px;"><span>${name}</span><span style="width:12px;height:12px;border-radius:50%;background:${THEMES[name].accent};display:inline-block;"></span></div>`;
      card.onclick = () => { haptic(); state.theme = name; applyTheme(); render(); };
      tg.appendChild(card);
    });
    panel.appendChild(tg);
  } else if (state.drawer === "settings") {
    panel.appendChild(makeDrawerHeader("FIDELBYTE CONTROL CORE"));
    const list = [
      ["Vibration", "Tactile pulse", "vibrate"],
      ["Key Preview", "Pop-up bubble", "preview"],
      ["Key Borders", "Crisp outlines", "borders"],
      ["Auto-Caps", "Start of sentence", "autoCaps"],
      ["Double-Space .", "Inserts ። or .", "doubleSpace"]
    ];
    list.forEach(([title, sub, key]) => {
      const row = document.createElement("div");
      row.className = "setting-row";
      row.innerHTML = `<div><div style="font-weight:700;font-size:13px;">${title}</div><div style="font-size:11px;color:#94A3B8;">${sub}</div></div>`;
      const lbl = document.createElement("label");
      lbl.className = "switch";
      const chk = document.createElement("input");
      chk.type = "checkbox";
      chk.checked = state.settings[key];
      chk.onchange = () => { state.settings[key] = chk.checked; applyTheme(); render(); };
      const sl = document.createElement("span");
      sl.className = "slider";
      lbl.appendChild(chk);
      lbl.appendChild(sl);
      row.appendChild(lbl);
      panel.appendChild(row);
    });
  }

  drawerSlot.appendChild(panel);
}

function renderEmojiGrid(grid) {
  grid.innerHTML = "";
  EMOJI_DATA.filter(e => !state.emojiQuery || e.k.includes(state.emojiQuery) || e.g.includes(state.emojiQuery))
    .forEach(e => {
      const cell = document.createElement("div");
      cell.className = "emoji-cell";
      cell.textContent = e.g;
      cell.onclick = () => { haptic(); insertText(e.g); };
      grid.appendChild(cell);
    });
}

function makeDrawerHeader(title) {
  const hdr = document.createElement("div");
  hdr.className = "drawer-hdr";
  hdr.innerHTML = `<div class="drawer-title"><span class="gold-dot"></span><span>${title}</span></div>`;
  const btn = document.createElement("button");
  btn.className = "done-btn";
  btn.textContent = "Done";
  btn.onclick = () => { haptic(); state.drawer = "none"; render(); };
  hdr.appendChild(btn);
  return hdr;
}

function renderKeys() {
  kbRows.innerHTML = "";

  if (state.isAmharic && !state.isSymbols) {
    AMHARIC_GRID.forEach((row, rIdx) => {
      const r = document.createElement("div");
      r.className = "kb-row" + (rIdx === 1 ? " pad-mid" : rIdx === 2 ? " pad-bot" : "");
      row.forEach(fam => {
        const ch = (FIDEL_FAMILIES[fam] || [fam])[state.vowelOrder] || fam;
        const k = document.createElement("div");
        k.className = "key" + (fam === state.activeFamily ? " active-family" : "");
        k.textContent = ch;
        if (CORNER_BADGES[fam]) {
          const b = document.createElement("span");
          b.className = "key-badge";
          b.textContent = CORNER_BADGES[fam];
          k.appendChild(b);
        }
        k.onclick = () => {
          haptic();
          showPreview(k, ch);
          state.activeFamily = fam;
          insertText(ch);
          if (state.topMode === "toolbar") state.topMode = "predictions";
          render();
        };
        r.appendChild(k);
      });
      if (rIdx === 2) r.appendChild(makeBackspaceKey());
      kbRows.appendChild(r);
    });
  } else {
    const rows = state.isSymbols ? SYMBOL_ROWS : ENGLISH_ROWS;
    rows.forEach((row, rIdx) => {
      const r = document.createElement("div");
      r.className = "kb-row" + (rIdx === 1 && !state.isSymbols ? " pad-mid" : "");
      if (rIdx === 2) {
        const sh = document.createElement("div");
        sh.className = "key fn" + (state.isShift && !state.isSymbols ? " shift-on" : "");
        sh.style.flex = "1.35";
        sh.textContent = state.isSymbols ? "1/2" : "⬆";
        sh.onclick = () => {
          haptic();
          if (state.isSymbols) state.isSymbols = false;
          else state.isShift = !state.isShift;
          render();
        };
        r.appendChild(sh);
      }
      row.forEach(raw => {
        const ch = !state.isSymbols && state.isShift ? raw.toUpperCase() : raw;
        const k = document.createElement("div");
        k.className = "key";
        k.textContent = ch;
        k.onclick = () => {
          haptic();
          showPreview(k, ch);
          insertText(ch);
          if (state.isShift && !state.isSymbols) state.isShift = false;
          if (!state.isSymbols && state.topMode === "toolbar") state.topMode = "predictions";
          render();
        };
        r.appendChild(k);
      });
      if (rIdx === 2) r.appendChild(makeBackspaceKey());
      kbRows.appendChild(r);
    });
  }

  // Bottom Action Row
  const bot = document.createElement("div");
  bot.className = "kb-row";

  const sym = document.createElement("div");
  sym.className = "key fn";
  sym.style.flex = "1.25";
  sym.textContent = state.isSymbols ? "ሀለ" : "?123";
  sym.onclick = () => { haptic(); state.isSymbols = !state.isSymbols; render(); };
  bot.appendChild(sym);

  const comma = document.createElement("div");
  comma.className = "key fn";
  comma.textContent = state.isAmharic && !state.isSymbols ? "፣" : ",";
  comma.onclick = () => { haptic(); insertText(comma.textContent); render(); };
  bot.appendChild(comma);

  const lang = document.createElement("div");
  lang.className = "key fn";
  lang.style.flex = "1.25";
  lang.style.fontSize = "11px";
  lang.style.lineHeight = "1.15";
  lang.innerHTML = state.isAmharic ? "AB<br>ሀለ" : "ሀለ<br>AB";
  lang.onclick = () => { haptic(); state.isAmharic = !state.isAmharic; state.isSymbols = false; render(); };
  bot.appendChild(lang);

  const space = document.createElement("div");
  space.className = "key";
  space.style.flex = "3.8";
  space.style.fontSize = "14px";
  space.style.fontWeight = "500";
  space.textContent = state.isAmharic ? "አማርኛ" : "English";
  space.onclick = () => {
    haptic();
    const now = Date.now();
    if (state.settings.doubleSpace && now - lastSpaceTime < 350) {
      deleteLast(1);
      insertText(state.isAmharic && !state.isSymbols ? "። " : ". ");
      lastSpaceTime = 0;
    } else {
      insertText(" ");
      lastSpaceTime = now;
    }
    render();
  };
  bot.appendChild(space);

  const period = document.createElement("div");
  period.className = "key fn";
  period.textContent = state.isAmharic && !state.isSymbols ? "።" : ".";
  period.onclick = () => { haptic(); insertText(period.textContent); render(); };
  bot.appendChild(period);

  const enter = document.createElement("div");
  enter.className = "key fn";
  enter.style.flex = "1.45";
  enter.textContent = "↵";
  enter.onclick = () => { haptic(); insertText("\n"); render(); };
  bot.appendChild(enter);

  kbRows.appendChild(bot);
}

function makeBackspaceKey() {
  const bk = document.createElement("div");
  bk.className = "key fn";
  bk.style.flex = "1.35";
  bk.textContent = "⌫";
  bk.onclick = () => { haptic(); deleteLast(1); render(); };
  return bk;
}

function render() {
  applyTheme();
  renderTopStrip();
  renderDrawer();
  renderKeys();
}

render();
</script>
</body>
</html>
