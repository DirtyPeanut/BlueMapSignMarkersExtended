const {test} = require("node:test");
const assert = require("node:assert/strict");
const vm = require("node:vm");
const fs = require("node:fs");
const path = require("node:path");
const source = fs.readFileSync(path.join(__dirname, "../../main/resources/reference/labels.js"), "utf8");

function sidebar(label, classes = ["bmsm-pin"]) {
  const data = {label, classes};
  const markers = new Map([["x1545_y64_z445", {data}]]);
  const markerSets = new Map([["landmarks", {markers}]]);
  const button = {title: "x1545_y64_z445"};
  const row = {
    textContent: label, nodeType: 1,
    closest: () => button, matches: () => true,
    set innerHTML(_) { assert.fail("Sign text must never become HTML"); }
  };
  let notify;
  const document = {body: {}, querySelectorAll: () => [row]};
  const window = {bluemap: {mapViewer: {markers: {markerSets}}}};
  class MutationObserver {
    constructor(callback) { notify = () => callback([{target: row, addedNodes: []}]); }
    observe() {}
  }
  vm.runInNewContext(source, {window, document, MutationObserver});
  return {row, data, notify};
}

test("shows the complete landmark and safely handles edits", () => {
  const {row, data, notify} = sidebar("Ancient Ruins of &lt;Unpronouncable&gt;");
  assert.equal(row.textContent, "Ancient Ruins of <Unpronouncable>");
  row.textContent = data.label = "A &amp; B &lt;img src=x&gt; &amp;lt;";
  notify();
  notify();
  assert.equal(row.textContent, "A & B <img src=x> &lt;");
  assert.equal(data.label, "A &amp; B &lt;img src=x&gt; &amp;lt;");
});

test("ignores other plugins and mismatched rows", () => {
  assert.equal(sidebar("&lt;other&gt;", []).row.textContent, "&lt;other&gt;");
  const {row, notify} = sidebar("Town");
  row.textContent = "Someone &amp; Else";
  notify();
  assert.equal(row.textContent, "Someone &amp; Else");
});
