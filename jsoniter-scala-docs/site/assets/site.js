document.querySelectorAll('pre.code').forEach(pre => {
  const button = document.createElement('button')
  button.type = 'button'
  button.textContent = 'Copy'
  button.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(pre.querySelector('code').textContent)
      button.textContent = 'Copied'
    } catch (e) {
      button.textContent = 'Failed'
    }
    setTimeout(() => button.textContent = 'Copy', 1500)
  })
  const box = document.createElement('div')
  box.className = 'code-box'
  pre.replaceWith(box)
  box.append(pre, button)
})

// Long tables show top 5 rows until the button is pressed. All rows are visible when scripts are turned off
document.querySelectorAll('table.expandable').forEach(table => {
  const rows = [...table.rows].slice(6) // the first one is the header
  if (rows.length === 0) return
  const button = document.createElement('button')
  const show = isExpanded => {
    rows.forEach(row => { row.hidden = !isExpanded })
    button.textContent = isExpanded ? 'Show top 5' : 'Show all ' + (table.rows.length - 1) + ' libraries'
    button.setAttribute('aria-expanded', isExpanded)
  }
  button.type = 'button'
  button.className = 'expand'
  button.addEventListener('click', () => {
    show(button.getAttribute('aria-expanded') === 'false')
    if (button.getBoundingClientRect().top < 0) table.scrollIntoView()
  })
  show(false)
  table.after(button)
})

const menu = document.getElementById('menu')
if (menu) {
  // Scrolls only the menu, not the page, to show the link to the current page
  const showCurrent = () => {
    const link = menu.querySelector('li a[aria-current]')
    if (link) menu.scrollTop = link.offsetTop - menu.clientHeight / 2
  }
  let position = 0
  document.querySelector('.menu-link').addEventListener('click', () => {
    if (location.hash !== '#menu') position = scrollY
  })
  // Returns to the same place of the page when the menu of small screens is closed
  addEventListener('hashchange', e => {
    if (location.hash === '#menu') showCurrent()
    else if (e.oldURL.endsWith('#menu')) scrollTo(0, position)
  })
  showCurrent()
}

// The link opens the same page of Scaladoc that is shown in the frame
const frame = document.querySelector('.scaladoc')
if (frame && frame.offsetParent) {
  const fullPage = document.querySelector('.full-page')
  // Scaladoc changes pages without loading of the frame, so take the address when the link is used
  const update = () => {
    try {
      const url = frame.contentWindow.location.href
      if (url !== 'about:blank') fullPage.href = url
    } catch (e) {} // frames aren't accessible when pages are opened from files
  }
  for (const event of ['pointerenter', 'pointerdown', 'focus', 'click']) fullPage.addEventListener(event, update)
  frame.addEventListener('load', () => {
    try {
      // Other sites can forbid to be shown in frames
      frame.contentDocument.addEventListener('click', e => {
        const link = e.target.closest('a[href]')
        if (link && link.host !== location.host) link.target = '_blank'
      }, true)
    } catch (e) {}
  })
}
