// Light/dark mode: saved choice → OS preference. Load in <head> (no defer) so the right mode applies before first paint.
(function () {
  var root = document.documentElement, KEY = "ui-mode";
  function system() { return window.matchMedia && matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light"; }
  function saved() { try { return localStorage.getItem(KEY); } catch (e) { return null; } }
  function apply(m) {
    root.setAttribute("data-mode", m);
    var meta = document.querySelector('meta[name="color-scheme"]');
    if (meta) meta.content = m;
  }
  apply(saved() || system());
  if (window.matchMedia) matchMedia("(prefers-color-scheme: dark)").addEventListener("change", function () { if (!saved()) apply(system()); });
  document.addEventListener("DOMContentLoaded", function () {
    var top = document.querySelector(".top");
    if (!top || top.querySelector(".mode-toggle")) return;
    var b = document.createElement("button");
    b.className = "pill mode-toggle";
    b.type = "button";
    b.title = "Toggle light / dark mode";
    b.setAttribute("aria-label", "Toggle light or dark mode");
    b.innerHTML = '<span class="sun" aria-hidden="true">☀</span><span class="moon" aria-hidden="true">☾</span>';
    b.onclick = function () {
      var next = root.getAttribute("data-mode") === "dark" ? "light" : "dark";
      try { localStorage.setItem(KEY, next); } catch (e) {}
      apply(next);
    };
    var slot = top.querySelector(".row") || top;
    slot.appendChild(b);
  });
})();
