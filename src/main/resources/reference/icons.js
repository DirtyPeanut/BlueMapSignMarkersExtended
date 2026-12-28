"use strict";
const byId = id => document.getElementById(id);
const query = byId("query"), results = byId("results");
const suggested = [
  ["Shops & services", ["diamond","emerald","gold_ingot","chest","barrel","bundle"]],
  ["Towns & community", ["bell","red_bed","bookshelf","lantern","oak_sign","clock"]],
  ["Transportation", ["minecart","rail","oak_boat","saddle","elytra","lead"]],
  ["Farms & food", ["wheat","carrot","apple","bread","cake","milk_bucket"]],
  ["Workshops", ["anvil","furnace","hopper","piston","redstone","bricks"]],
  ["Travel & portals", ["compass","map","spyglass","obsidian","ender_pearl","ender_eye"]],
  ["Parks & camps", ["oak_sapling","poppy","campfire","fishing_rod","honeycomb","feather"]],
  ["Mining & resources", ["iron_pickaxe","coal","iron_ingot","copper_ingot","amethyst_shard","torch"]],
  ["Events & games", ["goat_horn","jukebox","bow","shield","target","nether_star"]],
  ["Warnings & access", ["skeleton_skull","tnt","lava_bucket","barrier","trial_key","iron_door"]]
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

function appendIcons(grid, batch) {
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
}

function render() {
  const terms = query.value.toLowerCase().split(/[:_\s]+/).filter(Boolean);
  const grid = document.createDocumentFragment();
  const full = browse || terms.length > 0 || !picks.length;
  byId("suggested").setAttribute("aria-pressed", String(!full));
  byId("all").setAttribute("aria-pressed", String(full));
  if (!full) {
    let count = 0;
    for (const [category, items] of picks) {
      const title = document.createElement("h2");
      title.textContent = category;
      grid.append(title);
      appendIcons(grid, items);
      count += items.length;
    }
    results.replaceChildren(grid);
    byId("count").textContent = count + " suggested icons";
    byId("pager").hidden = byId("empty").hidden = true;
    return;
  }
  const matches = catalog.filter(({id}) => terms.every(t => id.includes(t)));
  const exact = terms.join("_");
  const best = matches.findIndex(item => item.id === exact);
  if (best > 0) matches.unshift(...matches.splice(best, 1));
  const pages = Math.ceil(matches.length / pageSize);
  const start = page * pageSize;
  const batch = matches.slice(start, start + pageSize);
  byId("pager").hidden = pages <= 1;
  byId("prev").disabled = page === 0;
  byId("next").disabled = page + 1 >= pages;
  byId("page").textContent = (page + 1) + " / " + pages;
  appendIcons(grid, batch);
  results.replaceChildren(grid);
  byId("empty").hidden = matches.length > 0;
  const total = matches.length.toLocaleString();
  byId("count").textContent = (pages > 1 ? (start + 1) + "–" + (start + batch.length) + " of " : "") +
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
  picks = suggested.map(([category, ids]) => [category, ids.map(id => lookup.get(id)).filter(Boolean)])
    .filter(([, items]) => items.length);
  byId("suggested").hidden = !picks.length;
  query.addEventListener("input", () => { browse = false; page = 0; render(); });
  byId("suggested").onclick = () => reset(false);
  byId("all").onclick = () => reset(true);
  byId("prev").onclick = () => { page--; render(); };
  byId("next").onclick = () => { page++; render(); };
  render();
}).catch(() => byId("count").textContent = "Icon list unavailable. Try reloading.");
