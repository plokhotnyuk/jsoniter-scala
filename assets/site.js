const siteRoot = new URL('..', document.currentScript.src)

// Wide code that can be scrolled should be accessible by keyboard
const codes = document.querySelectorAll('pre.code')
const updateFocusable = () => codes.forEach(pre => {
  if (pre.scrollWidth > pre.clientWidth) pre.tabIndex = 0
  else pre.removeAttribute('tabindex')
})
addEventListener('resize', updateFocusable)
updateFocusable()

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
if (frame) {
  // Results of the search have addresses like `docs/api/core.html#com/github/.../JsonReader.html#skip-94c`
  const moduleRoot = frame.getAttribute('src').replace(/(com\/|index\.html).*/, '')
  const showByAddress = () => {
    let path = location.hash.slice(1)
    try {
      path = decodeURIComponent(path)
    } catch (e) {} // names of operators can have `%`
    if (!/^(com\/github|io\/circe)\/[\w$\/-]+\.html(#.*)?$/.test(path)) return
    document.querySelector('.full-page').href = moduleRoot + path
    if (frame.contentWindow) frame.contentWindow.location.replace(new URL(moduleRoot + path, location.href))
  }
  addEventListener('hashchange', showByAddress)
  showByAddress()
}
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

// Shows one of tables with comparison, it is selected by a list in the header or by the address
const comparisons = [...document.querySelectorAll('table.versus')]
if (comparisons.length > 0) {
  const select = document.createElement('select')
  select.setAttribute('aria-label', 'Library to compare with')
  comparisons.forEach(table => select.add(new Option(table.dataset.title, table.id)))
  const checkbox = document.createElement('input')
  checkbox.type = 'checkbox'
  const label = document.createElement('label')
  label.className = 'differences'
  label.append(checkbox, ' Show only differences')
  comparisons[0].before(label)
  // Sections are opened and closed in all tables together, to stay the same when other library is selected
  const titles = [...comparisons[0].querySelectorAll('.section th')].map(th => th.textContent)
  const opened = new Set(titles.slice(0, 1))
  const showSections = () => comparisons.forEach(table => [...table.tBodies].forEach((body, i) => {
    body.classList.toggle('closed', !opened.has(titles[i]))
    body.querySelector('button').setAttribute('aria-expanded', opened.has(titles[i]))
  }))
  comparisons.forEach(table => table.querySelectorAll('.section th').forEach((th, i) => {
    const button = document.createElement('button')
    button.type = 'button'
    button.textContent = titles[i]
    button.addEventListener('click', () => {
      if (!opened.delete(titles[i])) opened.add(titles[i])
      showSections()
    })
    th.replaceChildren(button)
  }))
  showSections()
  const show = () => comparisons.forEach(table => {
    table.hidden = table.id !== select.value
    table.classList.toggle('only-differences', checkbox.checked)
    if (!table.hidden) table.tHead.rows[0].cells[2].replaceChildren(select)
  })
  const showByAddress = () => {
    const id = location.hash.slice(1)
    if (comparisons.some(table => table.id === id)) select.value = id
    show()
  }
  select.addEventListener('change', () => {
    history.replaceState(null, '', '#' + select.value) // to share the address
    show()
    select.focus() // it was moved to other table
  })
  checkbox.addEventListener('change', show)
  addEventListener('hashchange', showByAddress)
  select.value = 'circe'
  showByAddress()
}

// Search by texts of all pages. It is opened by the button or the `/` key, and its index is loaded only then
{
  const maxResults = 20
  const button = document.createElement('button')
  button.type = 'button'
  button.className = 'search-button'
  button.setAttribute('aria-label', 'Search')
  button.title = 'Search ( / )'
  button.innerHTML = '<svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true"><circle cx="8.5" cy="8.5" r="5.5"/>' +
    '<path d="M13 13l5 5"/></svg><span>Search</span>'
  const dialog = document.createElement('dialog')
  dialog.className = 'search'
  dialog.setAttribute('aria-label', 'Search in docs')
  dialog.innerHTML = '<form method="dialog"><input type="search" placeholder="Search in docs" aria-label="Search in docs" ' +
    'autocomplete="off" autocapitalize="off" spellcheck="false"><button>Close</button></form><p role="status"></p><ul></ul>'
  const input = dialog.querySelector('input')
  const status = dialog.querySelector('p')
  const list = dialog.querySelector('ul')

  let definitions

  const load = () => {
    if (window.searchIndex || document.getElementById('search-index')) return
    const script = document.createElement('script')
    script.id = 'search-index'
    script.src = new URL('assets/search.js', siteRoot)
    script.addEventListener('load', search)
    script.addEventListener('error', () => {
      script.remove() // to try again when the search is opened next time
      status.textContent = 'Failed to load the index, check your connection'
    })
    document.head.append(script)
  }

  // Words in headers are the most valuable, then beginnings of words, and then texts that repeat them
  const score = (entry, words) => {
    const page = entry.page.toLowerCase(), header = (entry.header || '').toLowerCase(), text = (entry.text || '').toLowerCase()
    let sum = 0
    for (const word of words) {
      const rate = (where, weight) => {
        const i = where.indexOf(word)
        return i < 0 ? 0 : i === 0 || !/[a-z0-9]/.test(where[i - 1]) ? weight * 2 : weight
      }
      const value = rate(header, header.length < 40 ? 12 : 10) + rate(page, header ? 4 : 12) + rate(text, 1) +
        Math.min(text.split(word).length - 1, 10) / 3
      if (value === 0) return 0
      sum += value
    }
    return text.includes(words.join(' ')) ? sum + 2 : sum
  }

  const highlighted = (text, words) => {
    const parts = document.createDocumentFragment()
    const lower = text.toLowerCase()
    for (let i = 0; i < text.length;) {
      let start = text.length, length = 0
      for (const word of words) {
        const j = lower.indexOf(word, i)
        if (j >= 0 && (j < start || (j === start && word.length > length))) {
          start = j
          length = word.length
        }
      }
      parts.append(text.slice(i, start))
      if (length > 0) {
        const mark = document.createElement('mark')
        mark.textContent = text.slice(start, start + length)
        parts.append(mark)
      }
      i = start + length
    }
    return parts
  }

  // Overloaded methods are shown once
  const apiEntries = () => {
    const seen = new Set()
    return Object.entries(window.apiIndex || {}).flatMap(([module, definitions]) => definitions.flatMap(x => {
      const owner = x.d.slice(x.d.lastIndexOf('.') + 1)
      const key = module + ' ' + x.d + ' ' + x.n
      if (x.k === 'static' || x.k === 'package' || seen.has(key)) return []
      seen.add(key)
      return [{ module, path: x.l, name: x.n, owner: owner === module ? '' : owner, kind: x.k, signature: x.t }]
    }))
  }

  // Definitions are found by their names and names of their owners only
  const scoreApi = (entry, words) => {
    const name = entry.name.toLowerCase(), owner = entry.owner.toLowerCase()
    let sum = 0
    for (const word of words) {
      const value = name === word ? 40 : name.startsWith(word) ? 9 : name.includes(word) ? 5 : owner.includes(word) ? 3 : 0
      if (value === 0) return 0
      sum += value
    }
    return entry.kind === 'def' || entry.kind === 'val' ? sum : sum + 1
  }

  // Scaladoc is shown with the menu, except small screens
  const apiUrl = entry => matchMedia('(max-width: 60rem)').matches ? 'api/' + entry.module + '/' + entry.path :
    'docs/api/' + entry.module + '.html#' + entry.path

  const excerpt = (text, words) => {
    const lower = text.toLowerCase()
    const phrase = lower.indexOf(words.join(' '))
    const found = words.map(word => lower.indexOf(word)).filter(i => i >= 0)
    const place = phrase >= 0 ? phrase : found.length > 0 ? Math.min(...found) : 0
    const start = place < 50 ? 0 : text.indexOf(' ', place - 50) + 1
    return (start > 0 ? '… ' : '') + text.slice(start, start + 150) + (start + 150 < text.length ? ' …' : '')
  }

  const search = () => {
    const words = [...new Set(input.value.toLowerCase().split(/\s+/).filter(word => word))]
    list.replaceChildren()
    if (words.length === 0) status.textContent = ''
    else if (!window.searchIndex) status.textContent = 'Loading…'
    else {
      definitions ||= apiEntries()
      const results = searchIndex.map(entry => [score(entry, words), entry])
        .concat(definitions.map(entry => [scoreApi(entry, words), entry])).filter(x => x[0] > 0)
        .sort((x, y) => y[0] - x[0]) // the order of the menu is kept for equal scores
      status.textContent = results.length === 0 ? 'Nothing found. Try fewer or shorter words' :
        results.length > maxResults ? 'Best ' + maxResults + ' of ' + results.length + ' results' :
          results.length === 1 ? '1 result' : results.length + ' results'
      list.append(...results.slice(0, maxResults).map(([, entry]) => {
        const link = document.createElement('a')
        link.href = new URL(entry.name ? apiUrl(entry) : entry.url, siteRoot)
        const title = document.createElement('strong')
        title.append(highlighted(entry.name || entry.header || entry.page, words))
        const text = document.createElement('small')
        if (entry.name) {
          const signature = document.createElement('code')
          signature.textContent = entry.kind + ' ' + entry.signature
          text.append(signature)
        } else text.append(highlighted(excerpt(entry.text || '', words), words))
        link.append(title, entry.name ? ' ' + (entry.owner || entry.module) + ', API' : entry.header ? ' ' + entry.page : '', text)
        const item = document.createElement('li')
        item.append(link)
        return item
      }))
    }
  }

  const open = () => {
    if (dialog.open) return
    load()
    dialog.showModal()
    input.select()
  }
  button.addEventListener('click', open)
  addEventListener('keydown', e => {
    if (e.key === '/' && !e.ctrlKey && !e.metaKey && !e.altKey && !e.target.closest?.('input, select, textarea')) {
      e.preventDefault()
      open()
    }
  })
  input.addEventListener('input', search)
  dialog.addEventListener('click', e => {
    // The click out of the content, or on the link to other place of the same page
    if (e.target === dialog || e.target.closest('a')) dialog.close()
  })
  dialog.addEventListener('keydown', e => {
    const links = [...list.querySelectorAll('a')]
    const i = links.indexOf(document.activeElement)
    if (e.key === 'ArrowDown' && i + 1 < links.length) links[i + 1].focus()
    else if (e.key === 'ArrowUp' && i >= 0) (links[i - 1] || input).focus()
    else if (e.key === 'Enter' && document.activeElement === input) {
      if (links.length > 0) links[0].click()
    } else return
    e.preventDefault()
  })
  document.querySelector('header nav').prepend(button)
  document.body.append(dialog)
}

// Switches the theme. It is stored by the same key as in Scaladoc, and only when it differs from the theme of the system
{
  const key = 'use-dark-theme'
  const root = document.documentElement
  const systemDark = matchMedia('(prefers-color-scheme: dark)')
  const button = document.createElement('button')
  button.type = 'button'
  button.className = 'theme-button'
  const isDark = () => root.dataset.theme ? root.dataset.theme === 'dark' : systemDark.matches
  const show = () => {
    const title = 'Switch to ' + (isDark() ? 'light' : 'dark') + ' theme'
    button.title = title
    button.setAttribute('aria-label', title)
    button.innerHTML = '<svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true">' + (isDark() ?
      '<circle cx="10" cy="10" r="3.5"/><path d="M10 1.5v2M10 16.5v2M1.5 10h2M16.5 10h2M4 4l1.4 1.4M14.6 14.6L16 16M4 16l1.4-1.4M14.6 5.4L16 4"/>' :
      '<path d="M17 11.5A7.2 7.2 0 1 1 8.5 3a5.7 5.7 0 0 0 8.5 8.5z" stroke-linejoin="round"/>') + '</svg>'
  }
  // Other tabs or Scaladoc could change the theme
  const load = () => {
    try {
      root.dataset.theme = { true: 'dark', false: 'light' }[localStorage.getItem(key)] || ''
    } catch (e) {} // the storage can be forbidden
    show()
  }
  button.addEventListener('click', () => {
    const dark = !isDark()
    root.dataset.theme = dark === systemDark.matches ? '' : dark ? 'dark' : 'light'
    try {
      // Scaladoc in the frame is notified about changes of the storage
      if (root.dataset.theme) localStorage.setItem(key, dark)
      else localStorage.removeItem(key)
    } catch (e) {}
    show()
  })
  systemDark.addEventListener('change', show)
  addEventListener('storage', load)
  addEventListener('pageshow', load)
  show()
  document.querySelector('.search-button').after(button)
}
