import json
import re
import time
import urllib.parse
import requests
from bs4 import BeautifulSoup


class Spider:
    _cache_store = {}

    def init(self, extend=""):
        self.extend = extend

    def getName(self):
        return self.__class__.__name__

    def homeContent(self, filter):
        return {"class": [], "list": []}

    def homeVideoContent(self):
        return {"list": []}

    def categoryContent(self, tid, pg, filter, extend):
        return {"list": [], "page": pg, "pagecount": 1, "limit": 20, "total": 0}

    def detailContent(self, ids):
        return {"list": []}

    def searchContent(self, key, quick, pg="1"):
        return {"list": []}

    def playerContent(self, flag, id, vipFlags):
        return {"parse": 0, "url": "", "header": {}}

    def localProxy(self, param):
        return [200, "text/plain", "", ""]

    def getProxyUrl(self, local=True):
        return "http://127.0.0.1:9978/proxy"

    def isVideoFormat(self, url):
        if not url:
            return False
        u = str(url).split("?")[0].lower()
        return any(
            u.endswith(ext)
            for ext in (".m3u8", ".mp4", ".mkv", ".flv", ".ts", ".avi", ".mov", ".webm", ".mp3")
        )

    def fetch(self, url, params=None, headers=None, cookies=None, timeout=10, verify=False):
        hdrs = {
            "User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }
        if isinstance(headers, dict):
            hdrs.update(headers)
        return requests.get(
            url,
            params=params,
            headers=hdrs,
            cookies=cookies,
            timeout=timeout,
            verify=verify,
        )

    def post(self, url, params=None, data=None, json=None, headers=None, cookies=None, timeout=10, verify=False):
        hdrs = {
            "User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }
        if isinstance(headers, dict):
            hdrs.update(headers)
        return requests.post(
            url,
            params=params,
            data=data,
            json=json,
            headers=hdrs,
            cookies=cookies,
            timeout=timeout,
            verify=verify,
        )

    def html(self, content):
        try:
            return BeautifulSoup(content, "lxml")
        except Exception:
            return BeautifulSoup(content, "html.parser")

    def cleanText(self, text):
        if text is None:
            return ""
        return re.sub(r"\s+", " ", str(text)).strip()

    def regStr(self, pattern, string, index=1):
        try:
            m = re.search(pattern, string, re.S | re.M)
            if m:
                return m.group(index)
        except Exception:
            pass
        return ""

    def getCache(self, key):
        entry = self._cache_store.get(key)
        if not entry:
            return None
        val, exp = entry
        if exp > 0 and time.time() > exp:
            self._cache_store.pop(key, None)
            return None
        return val

    def setCache(self, key, value, ttl=300):
        exp = time.time() + ttl if ttl and ttl > 0 else 0
        self._cache_store[key] = (value, exp)
