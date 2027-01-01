#!/bin/bash
# Checks the layout of all generated pages for smartphones, the menu of the start page, the search, and the switch of themes, and makes screenshots of pages that are passed as arguments:
#   ./check-layout.sh index.html docs/tutorials/getting-started.html
# Pages are opened in iframes, because headless Chrome doesn't support windows that are narrower than 500 pixels.
cd "$(dirname "$0")/target" || exit 1
chrome="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
options=(--headless=new --hide-scrollbars --allow-file-access-from-files --virtual-time-budget=20000)
mkdir -p layout
pages=$(cd site && find . -name '*.html' -not -path './api/*' | sed 's|^\./|"|;s|$|",|')
cat > layout/check.html <<HTML
<pre id="report"></pre>
<script type="module">
const report = []
for (const page of [$pages]) for (const width of [360, 390]) {
  const frame = document.createElement('iframe')
  frame.style.cssText = 'width:' + width + 'px;height:800px;border:0'
  frame.src = '../site/' + page
  await new Promise(resolve => { frame.onload = resolve; document.body.append(frame) })
  const doc = frame.contentDocument, view = frame.contentWindow
  const add = (problem, e) => report.push(page + ' ' + width + 'px: ' + problem + ' ' + (e ? e.outerHTML.slice(0, 100) : ''))
  if (doc.documentElement.scrollWidth > width) {
    add('horizontal scrolling of the page', [...doc.querySelectorAll('main *')].find(e =>
      e.getBoundingClientRect().right > width && !e.closest('pre')))
  }
  doc.querySelectorAll('nav a, button, .button').forEach(e => {
    const height = e.getBoundingClientRect().height
    if (height > 0 && height < 32) add('too small to tap', e)
  })
  doc.querySelectorAll('main *').forEach(e => {
    if ([...e.childNodes].some(n => n.nodeType === 3 && n.data.trim()) && parseFloat(view.getComputedStyle(e).fontSize) < 11)
      add('too small text', e)
  })
  frame.remove()
}
// The link to docs in the header of the start page should open the menu on small screens, and tutorials on wide ones
for (const width of [360, 390, 900, 1200]) {
  const frame = document.createElement('iframe')
  frame.style.cssText = 'width:' + width + 'px;height:800px;border:0'
  frame.src = '../site/index.html'
  await new Promise(resolve => { frame.onload = resolve; document.body.append(frame) })
  const doc = frame.contentDocument
  const links = [...doc.querySelectorAll('header nav a')].filter(link => link.offsetParent && link.textContent === 'Docs')
  const menu = doc.getElementById('menu')
  const isShown = () => menu !== null && menu.getBoundingClientRect().height > 0
  const click = async link => {
    link.click()
    await new Promise(resolve => setTimeout(resolve, 200))
  }
  const isSmall = width <= 960
  let isRight = links.length === 1 && !isShown() && (links[0].getAttribute('href') === '#menu') === isSmall
  if (isRight && isSmall) {
    frame.contentWindow.scrollTo(0, 500)
    await click(links[0])
    isRight = isShown() && doc.documentElement.scrollWidth <= width
    await click(menu.querySelector('.close'))
    isRight &&= !isShown() && frame.contentWindow.scrollY === 500
  }
  if (!isRight) report.push('index.html ' + width + 'px: the link to docs is broken')
  frame.remove()
}
// The search should find both pages and definitions of Scaladoc
const frame = document.createElement('iframe')
frame.src = '../site/index.html'
await new Promise(resolve => { frame.onload = resolve; document.body.append(frame) })
const doc = frame.contentDocument
doc.querySelector('.search-button').click()
const input = doc.querySelector('.search input')
input.value = 'readFromString'
input.dispatchEvent(new Event('input'))
for (let i = 0; i < 50 && !doc.querySelector('.search li'); i++) await new Promise(resolve => setTimeout(resolve, 100))
const links = [...doc.querySelectorAll('.search li a')].map(link => link.href)
if (!links.some(link => link.includes('/api/')) || !links.some(link => link.includes('/docs/how-tos/'))) report.push('the search is broken')
// The theme should be switched together with Scaladoc in the frame, and the theme of the system shouldn't be stored
frame.style.cssText = 'width:1200px;height:800px'
frame.src = '../site/docs/api/core.html'
await new Promise(resolve => { frame.onload = resolve })
const apiDoc = frame.contentDocument, api = apiDoc.querySelector('.scaladoc')
const isReady = () => api.contentDocument && api.contentDocument.querySelector('#theme-toggle')
for (let i = 0; i < 50 && !isReady(); i++) await new Promise(resolve => setTimeout(resolve, 100))
const isDark = () => frame.contentWindow.getComputedStyle(apiDoc.body).backgroundColor === 'rgb(28, 28, 28)'
const isApiDark = () => api.contentDocument.documentElement.classList.contains('theme-dark')
const wasDark = isDark()
for (const expected of [!wasDark, wasDark]) {
  apiDoc.querySelector('.theme-button').click()
  for (let i = 0; i < 50 && isApiDark() !== expected; i++) await new Promise(resolve => setTimeout(resolve, 100))
  if (isDark() !== expected || isApiDark() !== expected) report.push('the switch of themes is broken')
}
if (localStorage.getItem('use-dark-theme') !== null) report.push('the theme of the system is stored')
if (api.contentWindow.getComputedStyle(isReady()).display !== 'none') report.push('Scaladoc in the frame has own switch of themes')
document.getElementById('report').textContent = 'REP' + 'ORT\n' + ([...new Set(report)].join('\n') || 'OK') + '\nEN' + 'D'
</script>
HTML
result=$("$chrome" "${options[@]}" --user-data-dir="$PWD/layout/profile" --dump-dom "file://$PWD/layout/check.html" 2>/dev/null |
  sed -n '/REPORT/,/END/p' | sed '1d;$d;s/&lt;/</g;s/&gt;/>/g')
result="${result:-No report from the browser}"
echo "$result"
if [ -n "$GITHUB_ACTIONS" ] && [ "$result" != "OK" ]; then
  echo "::error title=Layout::$(echo "$result" | head -30 | cut -c1-300 | awk '{printf "%s%%0A", $0}')" # shown without opening of logs
fi
for page in "$@"; do
  name=$(echo "${page%.html}" | tr '/' '-')
  cat > "layout/$name.html" <<HTML
<body style="margin:0;display:flex;gap:20px;background:#888">
<iframe src="../site/$page" style="width:390px;height:${HEIGHT:-3000}px;border:0"></iframe>
<iframe src="../site/$page" onload="this.contentWindow.scrollTo(0,${HEIGHT:-3000})" style="width:390px;height:${HEIGHT:-3000}px;border:0"></iframe>
HTML
  "$chrome" "${options[@]}" --user-data-dir="$PWD/layout/profile" --window-size="800,${HEIGHT:-3000}" \
    --screenshot="$PWD/layout/$name.png" "file://$PWD/layout/$name.html" >/dev/null 2>&1
  echo "$PWD/layout/$name.png"
done
[ "$result" = "OK" ]
