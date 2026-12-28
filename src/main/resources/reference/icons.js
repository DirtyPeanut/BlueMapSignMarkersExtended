"use strict";
const byId = id => document.getElementById(id);
const query = byId("query"), short = byId("short"), results = byId("results");
let catalog = [], timer;

async function copy(code, element) {
  let copied = false;
  try {
    await navigator.clipboard.writeText(code);
    copied = true;
  } catch {
    // Non-HTTPS map hosts may only allow copying an active selection.
    const selection = window.getSelection();
    selection.selectAllChildren(element);
    try { copied = document.execCommand("copy"); } catch {}
    if (copied) selection.removeAllRanges();
  }
  byId("notice").textContent = copied ? "Copied " + code : "Code selected. Use Copy.";
  clearTimeout(timer);
  timer = setTimeout(() => byId("notice").textContent = "", 2200);
}

function render() {
  const terms = query.value.toLowerCase().split(/[:_\s]+/).filter(Boolean);
  const grid = document.createDocumentFragment();
  let count = 0;
  catalog.forEach((id, index) => {
    if ((short.checked && id.length > 8) || !terms.every(t => id.includes(t))) return;
    const button = document.createElement("button");
    const image = document.createElement("i");
    image.style.backgroundPosition = (-48 * (index % 42)) + "px " + (-48 * Math.floor(index / 42)) + "px";
    const title = document.createElement("b");
    title.textContent = id.replaceAll("_", " ").replace(/\b[a-z]/g, c => c.toUpperCase());
    const token = document.createElement("code");
    token.textContent = ":" + id + ":";
    button.setAttribute("aria-label", "Copy " + token.textContent);
    button.addEventListener("click", () => copy(token.textContent, token));
    button.append(image, title, token);
    grid.append(button);
    count++;
  });
  results.replaceChildren(grid);
  byId("empty").hidden = count !== 0;
  byId("count").textContent = count.toLocaleString() + " of " + catalog.length.toLocaleString() + " icons";
}

fetch("items.json").then(response => {
  if (!response.ok) throw new Error(response.status);
  return response.json();
}).then(items => {
  catalog = items;
  query.addEventListener("input", render);
  short.addEventListener("change", render);
  render();
}).catch(() => byId("count").textContent = "Icon list unavailable. Try reloading.");
