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
