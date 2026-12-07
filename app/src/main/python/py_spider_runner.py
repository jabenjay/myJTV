import hashlib
import importlib.util
import inspect
import json
import os
import sys
import threading

_LOCK = threading.Lock()
_INSTANCES = {}


def _to_json_str(res):
    if res is None:
        return "{}"
    if isinstance(res, str):
        return res
    try:
        return json.dumps(res, ensure_ascii=False)
    except Exception:
        return "{}"


def _get_spider(script_path, ext=""):
    key = (script_path, ext or "")
    with _LOCK:
        if key in _INSTANCES:
            return _INSTANCES[key]

        script_dir = os.path.dirname(os.path.abspath(script_path))
        if script_dir and script_dir not in sys.path:
            sys.path.insert(0, script_dir)

        mod_hash = hashlib.md5(script_path.encode("utf-8")).hexdigest()[:12]
        mod_name = f"tvbox_py_mod_{mod_hash}"
        spec = importlib.util.spec_from_file_location(mod_name, script_path)
        if spec is None or spec.loader is None:
            raise RuntimeError(f"Cannot load python spider: {script_path}")
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)

        spider_cls = getattr(module, "Spider", None)
        if spider_cls is None or not inspect.isclass(spider_cls):
            for _, obj in inspect.getmembers(module, inspect.isclass):
                if obj.__module__ == module.__name__ and hasattr(obj, "homeContent"):
                    spider_cls = obj
                    break
        if spider_cls is None:
            raise RuntimeError(f"No Spider class found in {script_path}")

        inst = spider_cls()
        if hasattr(inst, "init"):
            sig = inspect.signature(inst.init)
            if len(sig.parameters) >= 1:
                inst.init(ext or "")
            else:
                inst.init()

        _INSTANCES[key] = inst
        return inst


def clear_cache():
    with _LOCK:
        _INSTANCES.clear()


def home_content(script_path, ext=""):
    inst = _get_spider(script_path, ext)
    res = None
    try:
        res = inst.homeContent(True)
    except TypeError:
        res = inst.homeContent()
    if isinstance(res, dict) and not res.get("list") and hasattr(inst, "homeVideoContent"):
        try:
            hv = inst.homeVideoContent()
            if isinstance(hv, dict) and hv.get("list"):
                res = {**res, "list": hv["list"]}
        except Exception:
            pass
    return _to_json_str(res)


def category_content(script_path, ext, tid, pg, extend_json="{}"):
    inst = _get_spider(script_path, ext)
    try:
        ext_dict = json.loads(extend_json) if extend_json else {}
    except Exception:
        ext_dict = {}
    res = inst.categoryContent(str(tid), str(pg), False, ext_dict)
    return _to_json_str(res)


def search_content(script_path, ext, keyword, quick=False, pg="1"):
    inst = _get_spider(script_path, ext)
    sig = inspect.signature(inst.searchContent)
    params = [
        p for p in sig.parameters.values()
        if p.kind in (inspect.Parameter.POSITIONAL_ONLY, inspect.Parameter.POSITIONAL_OR_KEYWORD)
    ]
    if len(params) >= 3:
        res = inst.searchContent(keyword, bool(quick), str(pg))
    elif len(params) == 2:
        res = inst.searchContent(keyword, bool(quick))
    else:
        res = inst.searchContent(keyword)
    return _to_json_str(res)


def detail_content(script_path, ext, vod_id):
    inst = _get_spider(script_path, ext)
    res = inst.detailContent([str(vod_id)])
    return _to_json_str(res)


def player_content(script_path, ext, flag, vid_id, vip_flags_json="[]"):
    inst = _get_spider(script_path, ext)
    try:
        vip_flags = json.loads(vip_flags_json) if vip_flags_json else []
    except Exception:
        vip_flags = []
    sig = inspect.signature(inst.playerContent)
    params = [
        p for p in sig.parameters.values()
        if p.kind in (inspect.Parameter.POSITIONAL_ONLY, inspect.Parameter.POSITIONAL_OR_KEYWORD)
    ]
    if len(params) >= 3:
        res = inst.playerContent(str(flag), str(vid_id), vip_flags)
    elif len(params) == 2:
        res = inst.playerContent(str(flag), str(vid_id))
    else:
        res = inst.playerContent(str(vid_id))
    return _to_json_str(res)
