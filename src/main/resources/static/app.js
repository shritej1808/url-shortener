const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
const mine = () => JSON.parse(localStorage.getItem("snip-links") || "[]");
const save = (l) => localStorage.setItem("snip-links", JSON.stringify(l));
const kv = (o) => Object.entries(o).map(([k, v]) => `<div><span>${esc(k)}</span><b>${v}</b></div>`).join("") || "<small>no data</small>";

$("f").onsubmit = async (e) => {
  e.preventDefault();
  const f = Object.fromEntries(new FormData(e.target));
  const body = { url: f.url, alias: f.alias || null, expiresInDays: f.expiresInDays ? Number(f.expiresInDays) : null };
  const r = await fetch("/api/links", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) });
  const d = await r.json();
  if (!r.ok) { $("err").textContent = d.error || r.status; return; }
  $("err").textContent = "";
  save([{ code: d.code, shortUrl: d.shortUrl, targetUrl: d.targetUrl, token: d.manageToken }, ...mine()]);
  $("result").style.display = "";
  $("short").textContent = d.shortUrl;
  $("open").href = d.shortUrl;
  $("qr").src = `/api/links/${encodeURIComponent(d.code)}/qr.png`;
  $("token").textContent = d.manageToken;
  e.target.reset();
  renderMine();
};
$("copy").onclick = () => navigator.clipboard.writeText($("short").textContent).then(() => ($("copy").textContent = "Copied!"));

async function renderMine() {
  const list = mine();
  const rows = await Promise.all(list.map(async (l) => {
    const r = await fetch(`/api/links/${encodeURIComponent(l.code)}/stats`, { headers: { "X-Manage-Token": l.token } });
    return { ...l, stats: r.ok ? await r.json() : null };
  }));
  $("mine").innerHTML = rows.map((l) => `<tr><td><a href="${esc(l.shortUrl)}" target="_blank" rel="noopener">${esc(l.code)}</a></td>
    <td><small>${esc(l.targetUrl)}</small></td><td class="r">${l.stats ? l.stats.totalClicks : "gone"}</td>
    <td>${l.stats ? `<button class="pill" onclick="show('${esc(l.code)}')">Stats</button> <button class="pill" onclick="del('${esc(l.code)}')">Delete</button>` : ""}</td></tr>`).join("")
    || '<tr><td colspan="4" class="empty">Links you create in this browser show up here.</td></tr>';
}

window.show = async (code) => {
  const l = mine().find((x) => x.code === code);
  const s = await (await fetch(`/api/links/${encodeURIComponent(code)}/stats`, { headers: { "X-Manage-Token": l.token } })).json();
  $("stats").style.display = "";
  $("sTitle").textContent = `/${s.code} · ${s.humanClicks30d} clicks in 30 days`;
  $("sBots").textContent = `${s.botClicks30d} bot/preview hits excluded`;
  const max = Math.max(1, ...s.daily.map((d) => d.clicks));
  $("sDaily").innerHTML = s.daily.map((d) => `<div title="${d.day}: ${d.clicks}" style="height:${(d.clicks / max) * 100}%"></div>`).join("");
  $("sDevices").innerHTML = kv(s.devices);
  $("sBrowsers").innerHTML = kv(s.browsers);
  $("sRefs").innerHTML = kv(s.referrers);
  $("sCountries").innerHTML = kv(s.countries);
  $("stats").scrollIntoView({ behavior: "smooth" });
};
window.del = async (code) => {
  const l = mine().find((x) => x.code === code);
  if (!confirm(`Delete /${code}? The short link will stop working.`)) return;
  await fetch(`/api/links/${encodeURIComponent(code)}`, { method: "DELETE", headers: { "X-Manage-Token": l.token } });
  save(mine().filter((x) => x.code !== code));
  renderMine();
};
renderMine();
