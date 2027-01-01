; (function () {
  const supportsLocalStorage = (() => {
    try {
      localStorage.setItem('test', 'test');
      localStorage.removeItem('test');
      return true;
    } catch (e) {
      return false;
    }
  })();

  const settingKey = "use-dark-theme";

  function toggleDarkTheme(isDark) {
    currentlyDark = isDark
    // this triggers the `:root.theme-dark` rule from scalastyle.css,
    // which changes the values of a bunch of CSS color variables
    document.documentElement.classList.toggle("theme-dark", isDark);
    if (supportsLocalStorage) {
      if (isDark === colorSchemePrefMql.matches) localStorage.removeItem(settingKey);
      else localStorage.setItem(settingKey, isDark);
    }
  }

  /* Infer a dark/light theme preference from the user's system */
  const colorSchemePrefMql = window.matchMedia("(prefers-color-scheme: dark)");

  /* This needs to happen ASAP so we don't get a FOUC of bright colors before the dark theme is applied */
  const initiallyDark = (() => {
    const storedSetting = supportsLocalStorage && localStorage.getItem(settingKey);
    return (storedSetting === null) ? colorSchemePrefMql.matches : storedSetting === "true";
  })();
  let currentlyDark = initiallyDark;
  function showTheme() {
    const stored = supportsLocalStorage ? localStorage.getItem(settingKey) : null;
    currentlyDark = stored === null ? colorSchemePrefMql.matches : stored === "true";
    document.documentElement.classList.toggle("theme-dark", currentlyDark);
  }
  showTheme();
  window.addEventListener("storage", showTheme);
  window.addEventListener("pageshow", showTheme);

  /* Wait for the DOM to be loaded before we try to attach event listeners to things in the DOM */
  window.addEventListener("DOMContentLoaded", () => {
    const themeToggler = document.querySelector('#theme-toggle');
    const mobileThemeToggler = document.querySelector('#mobile-theme-toggle');
    mobileThemeToggler.addEventListener("click", e => {
      toggleDarkTheme(!currentlyDark);
    });

    themeToggler.addEventListener("click", e => {
      toggleDarkTheme(!currentlyDark);
    });

    /* Auto-swap the dark/light theme if the user changes it in their system */
    colorSchemePrefMql.addEventListener('change', e => {
      const preferDark = e.matches;
      showTheme();
    });
  });
})();
