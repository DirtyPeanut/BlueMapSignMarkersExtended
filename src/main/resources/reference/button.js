// BlueMap loads registered scripts relative to the web root, including subpath installs.
(() => {
  function mount() {
    /* button visibility */
    if (document.getElementById("signmarkers-link")) return;
    let bar = document.getElementById("bluemap-directories");
    if (!bar) {
      bar = document.createElement("nav");
      bar.id = "bluemap-directories";
      bar.setAttribute("aria-label", "Map directories");
      bar.style.cssText = "position:fixed;bottom:48px;left:14px;z-index:20;display:flex;gap:4px;flex-wrap:wrap;max-width:calc(100% - 28px);box-sizing:border-box";
      document.body.append(bar);
    }
    const link = document.createElement("a");
    link.id = "signmarkers-link";
    link.href = "signmarkers/icons.html";
    link.textContent = "Sign icons";
    link.target = "_blank";
    link.rel = "noopener";
    link.style.cssText = "background:#262423f5;color:#a0e080;padding:10px 12px;font:600 14px system-ui;text-decoration:none;max-width:100%;box-sizing:border-box;overflow-wrap:anywhere;box-shadow:inset 0 3px #ffffff25,inset 0 -4px #0003,0 3px #080707";
    bar.append(link);
  }
  if (document.body) mount();
  else document.addEventListener("DOMContentLoaded", mount, {once: true});
})();
