package com.jaben.jtv.data

import java.nio.charset.Charset
import java.util.Locale

/**
 * TV 端搜片首字母拼音与 T9 九宫格联想引擎：
 * 1. 基于 GB2312 汉字编码区间计算标准拼音首字母（覆盖常用 3755+ 一级汉字）+ 高频多音/生僻影视字补充映射；
 * 2. 支持 26 字母缩写联想（如 MZTK -> 名侦探柯南，KN -> 柯南）与 T9 九宫格数字联想（如 6985 -> 名侦探柯南）；
 * 3. 自动融合用户搜索历史、当前片库标题与内置热门片单。
 */
object PinyinSearchHelper {

    private val GB2312_CHARSET: Charset? = runCatching { Charset.forName("GB2312") }.getOrNull()

    private val GB_BOUNDARIES = intArrayOf(
        1601, 1637, 1833, 2078, 2274, 2302, 2433, 2594, 2787, 3106,
        3212, 3472, 3635, 3722, 3730, 3858, 4027, 4086, 4390, 4558,
        4684, 4925, 5249, 5590
    )
    private val GB_INITIALS = charArrayOf(
        'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K',
        'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'W',
        'X', 'Y', 'Z'
    )

    // 补充 GB2312 二级字库常见影视字与常见多音字主音
    private val EXTRA_PINYIN_MAP = mapOf(
        '吒' to 'Z', '哪' to 'N', '茜' to 'Q', '甄' to 'Z', '嬛' to 'H',
        '芈' to 'M', '琅' to 'L', '琊' to 'Y', '庆' to 'Q', '余' to 'Y',
        '枭' to 'X', '诡' to 'G', '秘' to 'M', '穹' to 'Q', '苍' to 'C',
        '诀' to 'J', '莲' to 'L', '长' to 'C', '相' to 'X', '思' to 'S',
        '庆' to 'Q', '狂' to 'K', '飙' to 'B', '漫' to 'M', '柯' to 'K',
        '侦' to 'Z', '探' to 'T', '南' to 'N', '名' to 'M', '鬼' to 'G',
        '灭' to 'M', '刃' to 'R', '进' to 'J', '击' to 'J', '巨' to 'J',
        '海' to 'H', '贼' to 'Z', '火' to 'H', '影' to 'Y', '忍' to 'R',
        '凡' to 'F', '修' to 'X', '仙' to 'X', '传' to 'Z', '斗' to 'D',
        '罗' to 'L', '大' to 'D', '陆' to 'L', '破' to 'P', '苍' to 'C',
        '遮' to 'Z', '天' to 'T', '完' to 'W', '美' to 'M', '世' to 'S',
        '界' to 'J', '吞' to 'T', '噬' to 'S', '星' to 'X', '空' to 'K',
        '三' to 'S', '体' to 'T', '流' to 'L', '浪' to 'L', '地' to 'D',
        '球' to 'Q', '周' to 'Z', '处' to 'C', '除' to 'C', '害' to 'H',
        '热' to 'R', '辣' to 'L', '滚' to 'G', '烫' to 'T', '飞' to 'F',
        '驰' to 'C', '人' to 'R', '生' to 'S', '繁' to 'F', '花' to 'H',
        '墨' to 'M', '雨' to 'Y', '云' to 'Y', '间' to 'J', '庆' to 'Q',
        '知' to 'Z', '否' to 'F', '应' to 'Y', '绿' to 'L', '肥' to 'F',
        '红' to 'H', '瘦' to 'S', '西' to 'X', '游' to 'Y', '记' to 'J',
        '红' to 'H', '楼' to 'L', '梦' to 'M', '水' to 'S', '浒' to 'H',
        '国' to 'G', '演' to 'Y', '义' to 'Y', '武' to 'W', '林' to 'L',
        '外' to 'W', '传' to 'Z', '亮' to 'L', '剑' to 'J', '潜' to 'Q',
        '伏' to 'F', '隐' to 'Y', '秘' to 'M', '角' to 'J', '落' to 'L',
        '沈' to 'S', '默' to 'M', '真' to 'Z', '相' to 'X', '唐' to 'T',
        '朝' to 'C', '诡' to 'G', '事' to 'S', '录' to 'L', '重' to 'C',
        '庆' to 'Q', '森' to 'S', '奥' to 'A', '特' to 'T', '曼' to 'M',
        '蜡' to 'L', '笔' to 'B', '小' to 'X', '新' to 'X', '哆' to 'D',
        '啦' to 'L', '梦' to 'M', '猫' to 'M', '和' to 'H', '老' to 'L',
        '鼠' to 'S', '熊' to 'X', '出' to 'C', '没' to 'M', '喜' to 'X',
        '羊' to 'Y', '灰' to 'H', '太' to 'T', '狼' to 'L', '黑' to 'H',
        '神' to 'S', '话' to 'H', '悟' to 'W', '空' to 'K', '肖' to 'X',
        '申' to 'S', '克' to 'K', '救' to 'J', '赎' to 'S', '阿' to 'A',
        '凡' to 'F', '达' to 'D', '复' to 'F', '仇' to 'C', '者' to 'Z',
        '联' to 'L', '盟' to 'M', '钢' to 'G', '铁' to 'T', '侠' to 'X',
        '蜘' to 'Z', '蛛' to 'Z', '蝙' to 'B', '蝠' to 'F', '星' to 'X',
        '际' to 'J', '穿' to 'C', '越' to 'Y', '盗' to 'D', '梦' to 'M',
        '间' to 'J', '谍' to 'D', '过' to 'G', '家' to 'J', '葬' to 'Z',
        '送' to 'S', '芙' to 'F', '莉' to 'L', '莲' to 'L', '咒' to 'Z',
        '术' to 'S', '回' to 'H', '战' to 'Z', '沧' to 'C', '元' to 'Y',
        '图' to 'T', '仙' to 'X', '逆' to 'N', '剑' to 'J', '来' to 'L',
        '牧' to 'M', '神' to 'S', '记' to 'J', '诛' to 'Z', '仙' to 'X'
    )

    val BUILTIN_HOT_TITLES = listOf(
        "名侦探柯南", "庆余年", "斗罗大陆", "凡人修仙传", "三体",
        "狂飙", "繁花", "琅琊榜", "甄嬛传", "知否知否应是绿肥红瘦",
        "唐朝诡事录", "莲花楼", "长相思", "苍兰诀", "墨雨云间",
        "周处除三害", "流浪地球", "热辣滚烫", "飞驰人生", "抓娃娃",
        "哪吒之魔童降世", "哪吒之魔童闹海", "长安三万里", "西游记", "武林外传",
        "亮剑", "隐秘的角落", "漫长的季节", "沉默的真相", "人民的名义",
        "觉醒年代", "鸡毛飞上天", "大明王朝1566", "白鹿原", "父母爱情",
        "士兵突击", "潜伏", "风筝", "伪装者", "仙剑奇侠传",
        "去有风的地方", "玫瑰的故事", "我的阿勒泰", "小巷人家", "永夜星河",
        "九重紫", "大奉打更人", "国色芳华", "白月梵星", "藏海传",
        "海贼王", "火影忍者", "鬼灭之刃", "进击的巨人", "咒术回战",
        "间谍过家家", "葬送的芙莉莲", "蜡笔小新", "哆啦A梦", "猫和老鼠",
        "灌篮高手", "龙珠", "死神", "银魂", "排球少年",
        "斗破苍穹", "完美世界", "吞噬星空", "遮天", "仙逆",
        "诛仙", "剑来", "沧元图", "牧神记", "一人之下",
        "狐妖小红娘", "画江湖之不良人", "时光代理人", "灵笼", "熊出没",
        "魔道祖师", "天官赐福", "雾山五行", "罗小黑战记", "大鱼海棠",
        "肖申克的救赎", "星际穿越", "盗梦空间", "阿凡达", "泰坦尼克号",
        "楚门的世界", "绿皮书", "教父", "辛德勒的名单", "阿甘正传",
        "忠犬八公的故事", "海上钢琴师", "美丽人生", "放牛班的春天", "寻梦环游记",
        "疯狂动物城", "千与千寻", "龙猫", "哈尔的移动城堡", "你的名字",
        "复仇者联盟", "钢铁侠", "蜘蛛侠", "蝙蝠侠", "奥本海默",
        "沙丘", "头号玩家", "黑客帝国", "指环王", "霍比特人",
        "哈利波特", "加勒比海盗", "速度与激情", "碟中谍", "007",
        "权力的游戏", "绝命毒师", "风骚律师", "怪奇物语", "黑镜",
        "浴血黑帮", "生活大爆炸", "老友记", "摩登家庭", "越狱",
        "纸牌屋", "神探夏洛克", "切尔诺贝利", "最后生还者", "辐射",
        "请回答1988", "黑暗荣耀", "鱿鱼游戏", "鬼怪", "信号",
        "机智的医生生活", "秘密森林", "大话西游", "无间道", "功夫",
        "让子弹飞", "我不是药神", "霸王别姬", "活着", "无名之辈",
        "满江红", "第二十条", "孤注一掷", "消失的她", "封神第一部",
        "万里归途", "长津湖", "红海行动", "战狼2", "药神",
        "奔跑吧", "极限挑战", "王牌对王牌", "歌手", "向往的生活",
        "明侦", "大侦探", "令人心动的offer", "再见爱人", "声生不息"
    )

    fun charInitial(ch: Char): Char? {
        if (ch in 'A'..'Z') return ch
        if (ch in 'a'..'z') return ch.uppercaseChar()
        if (ch in '0'..'9') return ch
        EXTRA_PINYIN_MAP[ch]?.let { return it }
        val cs = GB2312_CHARSET ?: return null
        val bytes = ch.toString().toByteArray(cs)
        if (bytes.size != 2) return null
        val b1 = bytes[0].toInt() and 0xFF
        val b2 = bytes[1].toInt() and 0xFF
        val code = (b1 - 160) * 100 + (b2 - 160)
        if (code < 1601 || code > 5589) return null
        for (i in 0 until GB_INITIALS.size) {
            if (code in GB_BOUNDARIES[i] until GB_BOUNDARIES[i + 1]) {
                return GB_INITIALS[i]
            }
        }
        return null
    }

    fun toInitials(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val ini = charInitial(ch)
            if (ini != null) sb.append(ini)
        }
        return sb.toString()
    }

    fun toT9Digits(text: String): String {
        val initials = toInitials(text)
        val sb = StringBuilder(initials.length)
        for (ch in initials) {
            sb.append(
                when (ch) {
                    in '0'..'9' -> ch
                    'A', 'B', 'C' -> '2'
                    'D', 'E', 'F' -> '3'
                    'G', 'H', 'I' -> '4'
                    'J', 'K', 'L' -> '5'
                    'M', 'N', 'O' -> '6'
                    'P', 'Q', 'R', 'S' -> '7'
                    'T', 'U', 'V' -> '8'
                    'W', 'X', 'Y', 'Z' -> '9'
                    else -> continue
                }
            )
        }
        return sb.toString()
    }

    /**
     * 根据用户输入（汉字、拼音首字母、或 T9 数字串）从历史/片库/热词中联想匹配词条
     */
    fun suggest(
        query: String,
        history: List<String>,
        extraTitles: List<String>,
        limit: Int = 60
    ): List<String> {
        val q = query.trim()
        val historySet = history.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val pool = LinkedHashSet<String>()
        BUILTIN_HOT_TITLES.forEach { t ->
            if (q.isNotEmpty() || t.trim().lowercase(Locale.ROOT) !in historySet) pool.add(t)
        }
        extraTitles.forEach { t ->
            val clean = t.trim()
            if (clean.isNotBlank() && (q.isNotEmpty() || clean.lowercase(Locale.ROOT) !in historySet)) pool.add(clean)
        }
        if (q.isNotEmpty()) {
            history.forEach { t ->
                val clean = t.trim()
                if (clean.isNotBlank()) pool.add(clean)
            }
        }

        if (q.isEmpty()) {
            return pool.take(21)
        }

        val qUpper = q.uppercase(Locale.ROOT).replace(" ", "")
        val isAllDigits = qUpper.all { it in '2'..'9' || it in '0'..'1' }

        data class Scored(val title: String, val score: Int)
        val scored = mutableListOf<Scored>()

        for (title in pool) {
            val clean = title.trim()
            if (clean.equals(q, ignoreCase = true)) {
                scored.add(Scored(clean, 1000))
                continue
            }
            if (clean.contains(q, ignoreCase = true)) {
                val bonus = if (clean.startsWith(q, ignoreCase = true)) 800 else 650
                scored.add(Scored(clean, bonus - clean.length))
                continue
            }
            val initials = toInitials(clean)
            if (initials.startsWith(qUpper)) {
                scored.add(Scored(clean, 550 - initials.length))
                continue
            }
            if (initials.contains(qUpper)) {
                scored.add(Scored(clean, 400 - initials.length))
                continue
            }
            if (isAllDigits) {
                val t9 = toT9Digits(clean)
                if (t9.startsWith(qUpper)) {
                    scored.add(Scored(clean, 500 - t9.length))
                    continue
                }
                if (t9.contains(qUpper)) {
                    scored.add(Scored(clean, 350 - t9.length))
                    continue
                }
            }
        }

        return scored
            .sortedWith(compareByDescending<Scored> { it.score }.thenBy { it.title.length })
            .map { it.title }
            .distinct()
            .take(limit)
    }
}
