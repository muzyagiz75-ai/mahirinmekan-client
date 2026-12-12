// Mahir'in Mekan Client - Client Ağı servisi (Cloudflare Worker + KV)
// KV bağlantı adı (binding): MM
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    const h = { "content-type": "application/json", "access-control-allow-origin": "*" };
    const out = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: h });
    if (req.method === "OPTIONS") return new Response(null, { headers: h });

    if (url.pathname === "/set" && req.method === "POST") {
      let b;
      try { b = await req.json(); } catch (e) { return out({ ok: false }, 400); }
      const id = String(b.id || "").toLowerCase();
      const s = parseInt(b.s, 10);
      const c = parseInt(b.c, 10);
      const k = b.k === undefined ? 0 : parseInt(b.k, 10);
      if (!UUID.test(id) || !(s >= -1 && s <= 30) || !(c >= -1 && c <= 30) || !(k >= 0 && k <= 65535)) return out({ ok: false }, 400);
      await env.MM.put(id, JSON.stringify({ s, c, k }), { expirationTtl: 7 * 86400 });
      return out({ ok: true });
    }

    if (url.pathname === "/get") {
      const ids = (url.searchParams.get("ids") || "")
        .split(",").map((x) => x.trim().toLowerCase()).filter((x) => UUID.test(x)).slice(0, 50);
      const res = {};
      await Promise.all(ids.map(async (id) => {
        const v = await env.MM.get(id);
        if (v) { try { res[id] = JSON.parse(v); } catch (e) {} }
      }));
      return out(res);
    }

    return out({ ok: true, name: "mahirinmekan-client" });
  },
};
