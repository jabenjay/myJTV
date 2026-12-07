// TVBox QuickJS Runtime Bridge: supports both modern __JS_SPIDER__ and classic drpy2 var rule = {...}

var _localStore = {};
var local = {
    get: function (k, d) {
        return Object.prototype.hasOwnProperty.call(_localStore, k) ? _localStore[k] : (d !== undefined ? d : "");
    },
    set: function (k, v) {
        _localStore[k] = v;
    }
};

var console = typeof console !== "undefined" ? console : {
    log: function () {},
    warn: function () {},
    error: function () {}
};

function atob(input) {
    var chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
    var str = String(input || "").replace(/=+$/, "");
    var output = "";
    for (var bc = 0, bs = 0, buffer, i = 0; (buffer = str.charAt(i++)); ~buffer && (bs = bc % 4 ? bs * 64 + buffer : buffer, bc++ % 4) ? (output += String.fromCharCode(255 & (bs >> ((-2 * bc) & 6)))) : 0) {
        buffer = chars.indexOf(buffer);
    }
    return output;
}

function btoa(input) {
    var chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
    var str = String(input || "");
    var output = "";
    for (var block = 0, charCode, i = 0, map = chars; str.charAt(i | 0) || (map = "=", i % 1); output += map.charAt(63 & (block >> (8 - (i % 1) * 8)))) {
        charCode = str.charCodeAt(i += 3 / 4);
        block = (block << 8) | charCode;
    }
    return output;
}

function urlencode(s) {
    return encodeURIComponent(String(s || ""));
}

function urljoin(base, rel) {
    rel = String(rel || "").trim();
    base = String(base || "").trim();
    if (!rel) return base;
    if (/^https?:\/\//i.test(rel)) return rel;
    if (rel.indexOf("//") === 0) {
        var m0 = base.match(/^(https?:)/i);
        return (m0 ? m0[1] : "https:") + rel;
    }
    var m = base.match(/^(https?:\/\/[^\/?#]+)([^?#]*)/i);
    if (!m) return rel;
    var origin = m[1];
    var basePath = m[2] || "/";
    if (rel.charAt(0) === "/") return origin + rel;
    var dir = basePath.replace(/\/[^\/]*$/, "/");
    return origin + dir + rel;
}

function req(url, options) {
    var opt = options || {};
    var method = String(opt.method || "GET").toUpperCase();
    var headersJson = JSON.stringify(opt.headers || {});
    var body = "";
    if (opt.data !== undefined && opt.data !== null) {
        body = typeof opt.data === "string" ? opt.data : JSON.stringify(opt.data);
    } else if (opt.body !== undefined && opt.body !== null) {
        body = typeof opt.body === "string" ? opt.body : JSON.stringify(opt.body);
    }
    var timeoutMs = Number(opt.timeout || 8000);
    var raw = __jools_req(String(url || ""), method, headersJson, body, timeoutMs);
    try {
        return JSON.parse(raw);
    } catch (e) {
        return { code: 0, content: String(raw || ""), headers: {} };
    }
}

function request(url, options) {
    var r = req(url, options);
    return r && typeof r.content === "string" ? r.content : "";
}

function fetch(url, options) {
    var r = req(url, options);
    var txt = r && typeof r.content === "string" ? r.content : "";
    var respObj = {
        ok: r && r.code >= 200 && r.code < 400,
        status: r ? (r.code || 0) : 0,
        headers: r ? (r.headers || {}) : {},
        text: function () { return Promise.resolve(txt); },
        json: function () { return Promise.resolve(JSON.parse(txt)); }
    };
    return Promise.resolve(respObj);
}

// 轻量 HTML 标签匹配与属性提取（兼容 drpy2 pdfa / pdfh / pd / jsp）
function _stripTags(s) {
    return String(s || "")
        .replace(/<script[\s\S]*?<\/script>/gi, "")
        .replace(/<style[\s\S]*?<\/style>/gi, "")
        .replace(/<[^>]+>/g, " ")
        .replace(/&nbsp;/gi, " ")
        .replace(/&amp;/gi, "&")
        .replace(/&lt;/gi, "<")
        .replace(/&gt;/gi, ">")
        .replace(/&quot;/gi, "\"")
        .replace(/\s+/g, " ")
        .trim();
}

function _matchElements(html, selector) {
    var h = String(html || "");
    var sel = String(selector || "").trim();
    if (!h || !sel) return [];

    // 支持逗号分隔多选器
    if (sel.indexOf(",") >= 0 && sel.indexOf("&&") < 0) {
        var multi = sel.split(",");
        for (var mi = 0; mi < multi.length; mi++) {
            var found = _matchElements(h, multi[mi].trim());
            if (found.length > 0) return found;
        }
        return [];
    }

    var parts = sel.split(/\s+/);
    var nodes = [h];
    for (var pi = 0; pi < parts.length; pi++) {
        var part = parts[pi].trim();
        if (!part) continue;
        var eqIdx = -1;
        var eqMatch = part.match(/:eq\((-?\d+)\)$/);
        if (eqMatch) {
            eqIdx = parseInt(eqMatch[1], 10);
            part = part.replace(/:eq\(-?\d+\)$/, "");
        }
        var tag = "*";
        var cls = "";
        var id = "";
        var idM = part.match(/#([A-Za-z0-9_-]+)/);
        if (idM) {
            id = idM[1];
            part = part.replace(/#[A-Za-z0-9_-]+/, "");
        }
        var clsM = part.match(/\.([A-Za-z0-9_-]+)/);
        if (clsM) {
            cls = clsM[1];
            part = part.replace(/\.[A-Za-z0-9_-]+/, "");
        }
        if (part && part !== "*") tag = part;

        var nextNodes = [];
        for (var ni = 0; ni < nodes.length; ni++) {
            var src = nodes[ni];
            var tagPat = tag === "*" ? "([a-zA-Z0-9]+)" : "(" + tag.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + ")";
            var re = new RegExp("<" + tagPat + "(\\s[^>]*)?>([\\s\\S]*?)<\\/\\1>", "gi");
            var m;
            var matchedForSrc = [];
            while ((m = re.exec(src)) !== null) {
                var attrs = m[2] || "";
                if (id && !new RegExp("\\bid\\s*=\\s*[\"']?" + id + "[\"']?", "i").test(attrs)) continue;
                if (cls && !new RegExp("\\bclass\\s*=\\s*[\"'][^\"']*\\b" + cls + "\\b", "i").test(attrs)) continue;
                matchedForSrc.push(m[0]);
            }
            // 自闭合标签兜底 (img/a/meta/input)
            if (matchedForSrc.length === 0 && (tag === "img" || tag === "meta" || tag === "source" || tag === "input")) {
                var reSelf = new RegExp("<" + tag + "(\\s[^>]*)?\\/?>", "gi");
                while ((m = reSelf.exec(src)) !== null) {
                    var attrs2 = m[1] || "";
                    if (id && !new RegExp("\\bid\\s*=\\s*[\"']?" + id + "[\"']?", "i").test(attrs2)) continue;
                    if (cls && !new RegExp("\\bclass\\s*=\\s*[\"'][^\"']*\\b" + cls + "\\b", "i").test(attrs2)) continue;
                    matchedForSrc.push(m[0]);
                }
            }
            if (eqIdx !== -1) {
                var idx = eqIdx < 0 ? matchedForSrc.length + eqIdx : eqIdx;
                if (idx >= 0 && idx < matchedForSrc.length) nextNodes.push(matchedForSrc[idx]);
            } else {
                for (var k = 0; k < matchedForSrc.length; k++) nextNodes.push(matchedForSrc[k]);
            }
        }
        nodes = nextNodes;
        if (nodes.length === 0) break;
    }
    return nodes;
}

function pdfa(html, rule) {
    var r = String(rule || "").trim();
    if (!r) return [];
    var segs = r.split("&&");
    var cur = [String(html || "")];
    for (var i = 0; i < segs.length; i++) {
        var seg = segs[i].trim();
        if (!seg) continue;
        var next = [];
        for (var j = 0; j < cur.length; j++) {
            var found = _matchElements(cur[j], seg);
            for (var k = 0; k < found.length; k++) next.push(found[k]);
        }
        cur = next;
    }
    return cur;
}

function pdfh(html, rule) {
    var r = String(rule || "").trim();
    if (!r) return "";
    var segs = r.split("&&");
    var attr = "Text";
    if (segs.length >= 2) {
        attr = segs.pop().trim();
    }
    var sel = segs.join(" ").trim();
    var target = sel ? (_matchElements(html, sel)[0] || "") : String(html || "");
    if (!target) return "";
    var attrLow = attr.toLowerCase();
    if (attrLow === "text") return _stripTags(target);
    if (attrLow === "html") return target;
    var am = target.match(new RegExp("\\b" + attr.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "\\s*=\\s*([\"'])([\\s\\S]*?)\\1", "i"));
    if (am) return am[2];
    var am2 = target.match(new RegExp("\\b" + attr.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "\\s*=\\s*([^\\s>]+)", "i"));
    return am2 ? am2[1] : "";
}

function pd(html, rule, baseUrl) {
    var val = pdfh(html, rule);
    if (!val) return "";
    return urljoin(baseUrl || (typeof rule_host !== "undefined" ? rule_host : ""), val);
}

var jsp = {
    pdfa: pdfa,
    pdfh: pdfh,
    pd: pd
};

var rule_host = "";

function _drpyBuildUrl(tmpl, vars) {
    var u = String(tmpl || "");
    for (var k in vars) {
        if (Object.prototype.hasOwnProperty.call(vars, k)) {
            u = u.split("{" + k + "}").join(String(vars[k] !== undefined ? vars[k] : ""));
        }
    }
    if (u.indexOf("http") !== 0 && rule_host) {
        u = urljoin(rule_host, u);
    }
    return u;
}

function _drpyParseList(html, parseStr, baseUrl) {
    if (!html || !parseStr || parseStr === "*") return [];
    var parts = String(parseStr).split(";");
    if (parts.length < 2) return [];
    var listRule = parts[0].trim();
    var titleRule = (parts[1] || "").trim();
    var picRule = (parts[2] || "").trim();
    var descRule = (parts[3] || "").trim();
    var urlRule = (parts[4] || "").trim();
    var items = pdfa(html, listRule);
    var out = [];
    for (var i = 0; i < items.length; i++) {
        var el = items[i];
        var name = titleRule ? pdfh(el, titleRule) : _stripTags(el);
        if (!name) continue;
        var pic = picRule ? pd(el, picRule, baseUrl) : "";
        var remarks = descRule ? pdfh(el, descRule) : "";
        var href = urlRule ? pd(el, urlRule, baseUrl) : "";
        if (!href) href = pd(el, "a&&href", baseUrl);
        if (!href) continue;
        out.push({
            vod_id: href,
            vod_name: name,
            vod_pic: pic,
            vod_remarks: remarks
        });
    }
    return out;
}

function _drpyHome() {
    if (typeof rule === "undefined") return { class: [], list: [] };
    rule_host = String(rule.host || "");
    if (typeof rule["预处理"] === "function") {
        try { rule["预处理"](); } catch (e) {}
    }
    var classes = [];
    if (rule.class_name && rule.class_url) {
        var names = String(rule.class_name).split("&");
        var urls = String(rule.class_url).split("&");
        for (var i = 0; i < names.length; i++) {
            var n = String(names[i] || "").trim();
            var u = String(urls[i] || n).trim();
            if (n) classes.push({ type_id: u, type_name: n });
        }
    } else if (rule.class_parse && rule_host) {
        var html = request(rule_host, { headers: rule.headers || {} });
        var cp = String(rule.class_parse).split(";");
        var els = pdfa(html, cp[0]);
        for (var j = 0; j < els.length; j++) {
            var tn = cp[1] ? pdfh(els[j], cp[1]) : _stripTags(els[j]);
            var tu = cp[2] ? pd(els[j], cp[2], rule_host) : "";
            if (tn && tu) classes.push({ type_id: tu, type_name: tn });
        }
    }
    var list = [];
    if (rule["推荐"] && rule["推荐"] !== "*" && rule_host) {
        var h2 = request(rule_host, { headers: rule.headers || {} });
        list = _drpyParseList(h2, rule["推荐"], rule_host);
    }
    return { class: classes, list: list };
}

function _drpyCategory(tid, pg) {
    if (typeof rule === "undefined") return { list: [] };
    rule_host = String(rule.host || "");
    var tmpl = rule.url || "";
    var target = _drpyBuildUrl(tmpl, {
        cateId: tid,
        tid: tid,
        catePg: pg || 1,
        pg: pg || 1
    });
    if (!target && /^https?:\/\//i.test(String(tid))) target = String(tid);
    if (!target) return { list: [] };
    var html = request(target, { headers: rule.headers || {} });
    var parseRule = rule["一级"] || "";
    return { list: _drpyParseList(html, parseRule, target) };
}

function _drpySearch(wd, pg) {
    if (typeof rule === "undefined") return { list: [] };
    rule_host = String(rule.host || "");
    var tmpl = rule.searchUrl || "";
    if (!tmpl) return { list: [] };
    var target = _drpyBuildUrl(tmpl, {
        wd: urlencode(wd),
        key: urlencode(wd),
        pg: pg || 1,
        catePg: pg || 1
    });
    var html = request(target, { headers: rule.headers || {} });
    var parseRule = (rule["搜索"] && rule["搜索"] !== "*") ? rule["搜索"] : (rule["一级"] || "");
    return { list: _drpyParseList(html, parseRule, target) };
}

function _drpyDetail(vodId) {
    if (typeof rule === "undefined") return { list: [] };
    rule_host = String(rule.host || "");
    var target = urljoin(rule_host, String(vodId || ""));
    var html = request(target, { headers: rule.headers || {} });
    var er = rule["二级"];
    var vodName = "";
    var vodPic = "";
    var vodContent = "";
    var vodPlayFrom = "默认线路";
    var vodPlayUrl = "";
    if (er && typeof er === "object") {
        vodName = er.title ? pdfh(html, String(er.title).split(";")[0]) : "";
        vodPic = er.img ? pd(html, String(er.img), target) : "";
        vodContent = er.content ? pdfh(html, String(er.content)) : "";
        var tabEls = er.tabs ? pdfa(html, er.tabs) : [];
        var listEls = er.lists ? pdfa(html, er.lists) : [];
        var flags = [];
        var groups = [];
        if (listEls.length > 0) {
            for (var i = 0; i < listEls.length; i++) {
                var f = tabEls[i] ? _stripTags(tabEls[i]) : ("线路" + (i + 1));
                flags.push(f || ("线路" + (i + 1)));
                var aEls = pdfa(listEls[i], "a");
                if (aEls.length === 0) aEls = [listEls[i]];
                var eps = [];
                for (var j = 0; j < aEls.length; j++) {
                    var en = _stripTags(aEls[j]) || ("第" + (j + 1) + "集");
                    var eu = pd(aEls[j], "a&&href", target);
                    if (eu) eps.push(en + "$" + eu);
                }
                groups.push(eps.join("#"));
            }
            vodPlayFrom = flags.join("$$$");
            vodPlayUrl = groups.join("$$$");
        }
    }
    return {
        list: [{
            vod_id: String(vodId || ""),
            vod_name: vodName || String(vodId || ""),
            vod_pic: vodPic,
            vod_content: vodContent,
            vod_play_from: vodPlayFrom,
            vod_play_url: vodPlayUrl
        }]
    };
}

function _drpyPlay(flag, id) {
    var target = String(id || "");
    if (typeof rule !== "undefined" && typeof rule.lazy === "function") {
        try {
            var input = target;
            var res = rule.lazy(input, flag);
            if (typeof res === "string" && res) {
                return { parse: 0, url: res };
            }
            if (res && typeof res === "object") {
                return res;
            }
        } catch (e) {}
    }
    var isDirect = /\.(m3u8|mp4|mkv|flv|ts)(\?|$)/i.test(target);
    return { parse: isDirect ? 0 : 1, url: target };
}

function _wrapResult(res) {
    if (res === undefined || res === null) return "{}";
    if (typeof res === "string") return res;
    return JSON.stringify(res);
}

function __tvbox_init(ext) {
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.init === "function") {
        return _wrapResult(__JS_SPIDER__.init(ext || ""));
    }
    if (typeof init === "function") {
        return _wrapResult(init(ext || ""));
    }
    return "{}";
}

function __tvbox_home() {
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.home === "function") {
        return _wrapResult(__JS_SPIDER__.home(true));
    }
    if (typeof home === "function") {
        return _wrapResult(home(true));
    }
    return _wrapResult(_drpyHome());
}

function __tvbox_category(tid, pg, extendJson) {
    var extObj = {};
    try { extObj = extendJson ? JSON.parse(extendJson) : {}; } catch (e) {}
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.category === "function") {
        return _wrapResult(__JS_SPIDER__.category(String(tid), String(pg), false, extObj));
    }
    if (typeof category === "function") {
        return _wrapResult(category(String(tid), String(pg), false, extObj));
    }
    return _wrapResult(_drpyCategory(tid, pg));
}

function __tvbox_search(wd, quick, pg) {
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.search === "function") {
        return _wrapResult(__JS_SPIDER__.search(String(wd), !!quick, String(pg || 1)));
    }
    if (typeof search === "function") {
        return _wrapResult(search(String(wd), !!quick, String(pg || 1)));
    }
    return _wrapResult(_drpySearch(wd, pg));
}

function __tvbox_detail(vodId) {
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.detail === "function") {
        return _wrapResult(__JS_SPIDER__.detail(String(vodId)));
    }
    if (typeof detail === "function") {
        return _wrapResult(detail(String(vodId)));
    }
    return _wrapResult(_drpyDetail(vodId));
}

function __tvbox_play(flag, id, vipFlagsJson) {
    var vips = [];
    try { vips = vipFlagsJson ? JSON.parse(vipFlagsJson) : []; } catch (e) {}
    if (typeof __JS_SPIDER__ !== "undefined" && typeof __JS_SPIDER__.play === "function") {
        return _wrapResult(__JS_SPIDER__.play(String(flag), String(id), vips));
    }
    if (typeof play === "function") {
        return _wrapResult(play(String(flag), String(id), vips));
    }
    return _wrapResult(_drpyPlay(flag, id));
}
