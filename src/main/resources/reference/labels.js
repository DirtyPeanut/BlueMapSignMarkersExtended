// BlueMap escapes marker labels for HTML but uses plain text in the marker list.
// Leave the underlying data and the HTML popup alone.
(() => {
  const selector = ".marker-item .marker-button[title] .info > .label";
  const entities = {"&lt;": "<", "&gt;": ">", "&amp;": "&"};

  function showLabel(row) {
    const encoded = row.textContent;
    if (!encoded.includes("&")) return;
    const id = row.closest(".marker-button").title;
    const sets = window.bluemap?.mapViewer?.markers?.markerSets;
    if (!sets) return;
    for (const set of sets.values()) {
      const pin = set.markers?.get(id)?.data;
      if (pin?.label !== encoded || !pin.classes?.includes("bmsm-pin")) continue;
      // Decode only the three entities BlueMap creates, exactly once.
      const text = encoded.replace(/&(?:lt|gt|amp);/g, entity => entities[entity]);
      if (text !== encoded) row.textContent = text;
      return;
    }
  }

  const observer = new MutationObserver(changes => {
    for (const change of changes) {
      const target = change.target.nodeType === 3 ? change.target.parentElement : change.target;
      if (target?.matches(selector)) showLabel(target);
      for (const node of change.addedNodes) {
        if (node.nodeType !== 1) continue;
        if (node.matches(selector)) showLabel(node);
        else node.querySelectorAll(selector).forEach(showLabel);
      }
    }
  });
  observer.observe(document.body, {childList: true, subtree: true, characterData: true});
  document.querySelectorAll(selector).forEach(showLabel);
})();
