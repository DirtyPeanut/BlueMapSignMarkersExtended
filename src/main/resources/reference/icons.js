"use strict";
const byId = id => document.getElementById(id);
const query = byId("query"), lengthFilter = byId("length"), results = byId("results");
const suggested = [
  "carrot", "wheat", "bread", "cake", "emerald", "chest",
  "minecart", "rail", "oak_boat", "elytra", "saddle", "compass",
  "red_bed", "bell", "book", "anvil", "potion", "diamond",
  "campfire", "lantern", "beacon", "map", "bow", "shield"
];
const pageSize = 24;
let catalog = [], picks = [], timer, page = 0, browse = false;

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
  const searching = terms.length > 0;
  const full = browse || searching;
  const matches = (full ? catalog : picks).filter(({id}) =>
    (lengthFilter.value !== "short" || id.length <= 8) && terms.every(t => id.includes(t)));
  const exact = terms.join("_");
  const best = matches.findIndex(item => item.id === exact);
  if (best > 0) matches.unshift(...matches.splice(best, 1));
  const pages = Math.ceil(matches.length / pageSize);
  const start = page * pageSize;
  const batch = matches.slice(start, start + pageSize);
  byId("suggested").setAttribute("aria-pressed", String(!full));
  byId("all").setAttribute("aria-pressed", String(full));
  byId("pager").hidden = pages <= 1;
  byId("prev").disabled = page === 0;
  byId("next").disabled = page + 1 >= pages;
  byId("page").textContent = (page + 1) + " / " + pages;
  batch.forEach(({id, index}) => {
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
  });
  results.replaceChildren(grid);
  byId("empty").hidden = matches.length > 0;
  const total = matches.length.toLocaleString();
  byId("count").textContent = !full ? total + " suggested icons" :
    (pages > 1 ? (start + 1) + "–" + (start + batch.length) + " of " : "") +
    total + (matches.length === 1 ? " icon" : " icons");
}

function reset(all) {
  page = 0;
  browse = all;
  query.value = "";
  render();
}

fetch("items.json").then(response => {
  if (!response.ok) throw new Error(response.status);
  return response.json();
}).then(items => {
  catalog = items.map((id, index) => ({id, index}));
  const lookup = new Map(catalog.map(item => [item.id, item]));
  picks = suggested.map(id => lookup.get(id)).filter(Boolean);
  if (!picks.length) picks = catalog.slice(0, pageSize);
  query.addEventListener("input", () => { browse = false; page = 0; render(); });
  lengthFilter.addEventListener("change", () => { page = 0; render(); });
  byId("suggested").onclick = () => reset(false);
  byId("all").onclick = () => reset(true);
  byId("prev").onclick = () => { page--; render(); };
  byId("next").onclick = () => { page++; render(); };
  render();
}).catch(() => byId("count").textContent = "Icon list unavailable. Try reloading.");
