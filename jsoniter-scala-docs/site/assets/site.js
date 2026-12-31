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
