package com.fengkao.timetable.ui.schedule

import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 课程名 → 矢量图标。
 *
 * 规则匹配用「关键词包含」而不是精确相等：教务导出的课名长得千奇百怪
 * （《毛泽东思想和中国特色社会主义理论体系概论》、高等数学(下)、大学物理实验A……），
 * 用关键词才能覆盖住同一类课。顺序敏感：越具体的规则必须排在越前面，
 * 否则「大学物理实验」会被「物理」先吃掉 Icon，拿不到更贴切的实验图标。
 *
 * 全部匹配不上时返回 null，调用方降级成课程首字（保留原来的课程配色）。
 */
object CourseIcons {

    /** 命中即返回；[keywords] 里任一子串出现在课名里就算命中。 */
    private class Rule(val icon: ImageVector, vararg val keywords: String)

    private val rules: List<Rule> by lazy(LazyThreadSafetyMode.NONE) {
        listOf(
        // —— 数学 / 统计 ——
        Rule(AppIcons.Outlined.Calculate, "高等数学", "高数", "数学分析", "微积分", "代数", "几何", "微分方程", "离散数学", "数学"),
        Rule(AppIcons.Outlined.Functions, "线性代数", "矩阵"),
        Rule(
            AppIcons.Outlined.QueryStats, "概率论", "数理统计", "统计学", "统计", "数据分析", "生物统计",
            "计量经济", "抽样",
        ),
        Rule(AppIcons.Outlined.Numbers, "数值分析", "计算方法", "数论"),

        // —— 物理 / 化学 / 材料 / 天文 ——
        Rule(AppIcons.Outlined.Science, "大学物理", "普通物理", "物理实验", "物理学", "物理"),
        Rule(AppIcons.Outlined.Biotech, "生物化学", "生化", "分子生物", "细胞生物", "微生物", "遗传学", "生物学", "生物"),
        Rule(AppIcons.Outlined.Bloodtype, "化学实验", "有机化学", "无机化学", "分析化学", "物理化学", "化学"),
        Rule(AppIcons.Outlined.Spa, "材料", "高分子", "冶金", "复合材料"),
        Rule(AppIcons.Outlined.Satellite, "天文学", "天体物理", "航天", "航空宇航", "空间"),
        Rule(AppIcons.Outlined.Storm, "大气科学", "气象", "海洋科学", "海洋"),
        Rule(AppIcons.Outlined.Terrain, "地质", "地球物理", "地球化学", "地理信息", "测绘"),
        Rule(AppIcons.Outlined.Water, "水利", "水文", "给排水", "水资源"),
        Rule(AppIcons.Outlined.Waves, "流体力学", "流体", "船舶"),
        Rule(AppIcons.Outlined.ElectricBolt, "电磁场", "电工", "电路", "电气", "电机"),
        Rule(AppIcons.Outlined.Bolt, "电力系统", "高电压", "输配电", "新能源"),

        // —— 计算机 / 电子 / 通信 ——
        Rule(
            AppIcons.Outlined.Code, "程序设计", "编程", "面向对象", "数据结构", "算法", "软件工程", "软件",
            "代码", "Python", "Java", "C语言", "C++", "Web开发", "前端", "后端",
        ),
        Rule(AppIcons.Outlined.Terminal, "操作系统", "编译原理", "系统结构", "Linux", "数据库"),
        Rule(AppIcons.Outlined.Computer, "计算机基础", "计算机", "微机原理", "单片机", "嵌入式"),
        Rule(AppIcons.Outlined.Storage, "数据库", "数据挖掘", "大数据", "数据仓库", "数据科学"),
        Rule(AppIcons.Outlined.SmartToy, "人工智能", "机器学习", "深度学习", "神经网络", "模式识别", "智能"),
        Rule(AppIcons.Outlined.Hub, "计算机网络", "网络", "组网", "网络安全", "信息安全", "密码学"),
        Rule(AppIcons.Outlined.Memory, "数字电路", "模拟电路", "数电", "模电", "集成电路", "微电子"),
        Rule(AppIcons.Outlined.Radio, "通信", "信号与系统", "信号处理", "射频", "微波", "天线"),
        Rule(AppIcons.Outlined.Wifi, "物联网", "传感", "无线"),
        Rule(AppIcons.Outlined.Devices, "人机交互", "多媒体", "虚拟现实", "图形学"),
        Rule(AppIcons.Outlined.Animation, "动画", "游戏", "数媒", "数字媒体"),
        Rule(AppIcons.Outlined.SmartDisplay, "电视", "影视制作", "编导，摄像"),
        Rule(AppIcons.Outlined.Slideshow, "多媒体技术", "课件"),

        // —— 电子信息大类兜底 ——
        Rule(AppIcons.Outlined.Router, "电子信息", "电子"),

        // —— 机械 / 建筑 / 土木 ——
        Rule(AppIcons.Outlined.Engineering, "机械设计", "机械原理", "机械制造", "机械工程", "机械"),
        Rule(AppIcons.Outlined.PrecisionManufacturing, "数控", "制造", "加工", "模具", "焊接"),
        Rule(AppIcons.Outlined.DirectionsCar, "汽车", "车辆", "内燃机", "新能源汽车"),
        Rule(AppIcons.Outlined.Architecture, "建筑设计", "建筑构造", "城市规划", "建筑学", "建筑"),
        Rule(AppIcons.Outlined.Straighten, "工程制图", "机械制图", "公差", "测量学", "施工"),
        Rule(AppIcons.Outlined.Construction, "土木工程", "结构力学", "材料力学", "土木", "桥梁", "岩土", "地基"),
        Rule(AppIcons.Outlined.Apartment, "工程管理", "工程造价", "项目管理"),
        Rule(AppIcons.Outlined.Factory, "工业工程", "生产管理", "物流工程"),
        Rule(AppIcons.Outlined.Inventory, "物流", "供应链", "仓储"),
        Rule(AppIcons.Outlined.LocalShipping, "运输", "交通运输", "铁道", "轨道交通"),
        Rule(AppIcons.Outlined.Explore, "旅游管理", "旅游", "酒店管理", "会展"),

        // —— 经济 / 管理 / 商务 ——
        Rule(AppIcons.Outlined.Paid, "财务管理", "会计", "审计", "成本会计", "税法"),
        Rule(AppIcons.Outlined.AttachMoney, "金融", "经济学", "货币银行", "证券", "投资", "保险"),
        Rule(
            AppIcons.Outlined.Business, "管理学", "工商管理", "企业管理", "市场营销", "营销", "人力资源",
            "组织行为", "战略",
        ),
        Rule(AppIcons.Outlined.Receipt, "电子商务", "商务", "贸易", "国际贸易", "报关"),
        Rule(AppIcons.Outlined.AccountTree, "概率", "决策", "运筹", "博弈"),
        Rule(AppIcons.Outlined.Insights, "经济", "宏观", "微观", "产业"),
        Rule(AppIcons.Outlined.Storefront, "连锁经营", "门店", "零售"),
        Rule(AppIcons.Outlined.Handshake, "谈判", "公共关系", "客户关系"),
        Rule(AppIcons.Outlined.CalendarMonth, "行政管理", "公共管理", "公共事业"),
        Rule(AppIcons.Outlined.Event, "活动策划", "会展策划", "策划"),

        // —— 文法史哲 ——
        Rule(AppIcons.Outlined.Policy, "思想政治", "马克思", "毛泽东", "邓小平", "三个代表", "科学发展观",
            "习近平新时代中国特色社会主义思想", "形势与政策", "思政"),
        Rule(AppIcons.Outlined.Balance, "法学", "法律", "宪法", "民法", "刑法", "诉讼法", "法理学", "知识产权"),
        Rule(AppIcons.Outlined.Gavel, "司法", "仲裁", "审判"),
        Rule(AppIcons.Outlined.Description, "公文写作", "应用文", "写作", "论文"),
        Rule(AppIcons.Outlined.History, "历史", "史学", "近代史", "党史"),
        Rule(AppIcons.Outlined.Psychology, "心理", "教育学", "教育心理", "认知"),
        Rule(AppIcons.Outlined.Translate, "英语", "大学英语", "外语", "日语", "俄语", "法语", "德语", "翻译",
            "听说", "口语", "商务英语"),
        Rule(AppIcons.Outlined.InterpreterMode, "口译", "同传", "笔译"),
        Rule(AppIcons.Outlined.Language, "语言学", "语言", "汉语", "古汉语", "现代汉语", "语言文字"),
        Rule(AppIcons.Outlined.AutoStories, "大学语文", "语文", "文学", "阅读", "经典"),
        Rule(AppIcons.Outlined.LocalLibrary, "文献检索", "信息检索", "图书馆"),
        Rule(AppIcons.Outlined.Newspaper, "新闻", "传播", "新闻学", "广告", "编辑出版"),
        Rule(AppIcons.Outlined.RecordVoiceOver, "播音", "主持", "演讲", "口才"),
        Rule(AppIcons.Outlined.Groups, "社会学", "社会工作", "人类学", "民族学", "社会工作"),
        Rule(AppIcons.Outlined.VolunteerActivism, "志愿服务", "公益"),
        Rule(AppIcons.Outlined.School, "教育", "教师", "教学论", "课程与教学"),

        // —— 艺术 / 设计 / 音乐 / 影视 ——
        Rule(AppIcons.Outlined.Palette, "美术", "绘画", "造型", "艺术", "油画", "国画", "版画", "陶艺"),
        Rule(AppIcons.Outlined.Brush, "书法", "国画", "写意", "工笔"),
        Rule(AppIcons.Outlined.Draw, "素描", "速写", "手绘", "插画", "平面设计", "视觉传达"),
        Rule(AppIcons.Outlined.ColorLens, "色彩", "构成", "装饰", "服装设计", "染织"),
        Rule(AppIcons.Outlined.MusicNote, "音乐", "乐理", "声乐", "视唱", "练耳", "民乐", "管弦"),
        Rule(AppIcons.Outlined.Piano, "钢琴", "键盘", "器乐"),
        Rule(AppIcons.Outlined.GraphicEq, "舞蹈", "形体", "合唱", "指挥"),
        Rule(AppIcons.Outlined.Headphones, "录音", "音频", "播音主持"),
        Rule(AppIcons.Outlined.Theaters, "戏剧", "表演", "戏曲", "话剧"),
        Rule(AppIcons.Outlined.SmartDisplay, "影视", "摄影摄像", "广播电视"),
        Rule(AppIcons.Outlined.PhotoCamera, "摄影", "摄像"),
        Rule(AppIcons.Outlined.Camera, "照相", "影像"),
        Rule(AppIcons.Outlined.Animation, "动画", "动漫"),

        // —— 体育 / 军事 / 健康 ——
        Rule(AppIcons.Outlined.FitnessCenter, "体育", "田径", "篮球", "足球", "排球", "乒乓球", "羽毛球",
            "网球", "游泳", "健美", "武术", "太极", "瑜伽", "体操", "体质"),
        Rule(AppIcons.Outlined.SportsBasketball, "篮球"),
        Rule(AppIcons.Outlined.SportsSoccer, "足球"),
        Rule(AppIcons.Outlined.SportsTennis, "网球", "乒乓球", "羽毛球"),
        Rule(AppIcons.Outlined.SelfImprovement, "瑜伽", "太极", "养生", "心理健康"),
        Rule(AppIcons.Outlined.DirectionsBike, "自行车", "骑行"),
        Rule(AppIcons.Outlined.MedicalServices, "临床", "内科", "外科", "妇产", "儿科", "病理", "诊断"),
        Rule(AppIcons.Outlined.MonitorHeart, "生理", "解剖", "药理", "医学", "护理"),
        Rule(AppIcons.Outlined.Vaccines, "免疫", "预防医学", "流行病", "公共卫生"),
        Rule(AppIcons.Outlined.LocalHospital, "康复", "急诊", "全科"),
        Rule(AppIcons.Outlined.Medication, "药学", "药物", "制药"),
        Rule(AppIcons.Outlined.LocalPharmacy, "药剂", "调剂"),
        Rule(AppIcons.Outlined.HealthAndSafety, "卫生", "健康", "营养", "食品安全"),
        Rule(AppIcons.Outlined.Restaurant, "烹饪", "食品", "餐饮", "营养配餐"),
        Rule(AppIcons.Outlined.LocalCafe, "茶艺", "茶", "咖啡", "酒水"),
        Rule(AppIcons.Outlined.WineBar, "酒", "葡萄与葡萄酒"),
        Rule(AppIcons.Outlined.Nature, "军事理论", "国防", "军事"),

        // —— 农林 / 生态 / 动医 ——
        Rule(AppIcons.Outlined.Agriculture, "农学", "作物", "栽培", "育种", "农机", "农业"),
        Rule(AppIcons.Outlined.Grass, "草坪", "牧草", "园林"),
        Rule(AppIcons.Outlined.Forest, "林学", "森林", "林业"),
        Rule(AppIcons.Outlined.LocalFlorist, "园艺", "花卉", "插花", "景观"),
        Rule(AppIcons.Outlined.Grain, "种子", "粮食", "作物育种"),
        Rule(AppIcons.Outlined.Eco, "生态", "环境科学", "环境工程", "环境保护", "环境"),
        Rule(AppIcons.Outlined.Pets, "兽医", "动物", "畜牧", "宠物"),
        Rule(AppIcons.Outlined.EmojiNature, "植物", "昆虫", "生物学基础"),

        // —— 地理 / 海洋 / 气象 ——
        Rule(AppIcons.Outlined.Map, "地图学", "地图", "地理"),
        Rule(AppIcons.Outlined.Public, "国际", "世界", "全球"),
        Rule(AppIcons.Outlined.TravelExplore, "考察", "户外", "野外"),
        Rule(AppIcons.Outlined.Landscape, "地貌", "自然地理"),
        Rule(AppIcons.Outlined.Layers, "地层", "沉积", "岩土"),
        Rule(AppIcons.Outlined.Anchor, "港口", "航海", "港口航道"),
        Rule(AppIcons.Outlined.Sailing, "航海技术", "轮机"),
        Rule(AppIcons.Outlined.Tsunami, "灾害", "防灾", "减灾"),

        // —— 交叉 / 通识 / 创新创业 ——
        Rule(AppIcons.Outlined.Lightbulb, "创新创业", "创新", "创业", "创造学", "TRIZ"),
        Rule(AppIcons.Outlined.EmojiEvents, "竞赛", "赛事", "职业规划"),
        Rule(AppIcons.Outlined.Security, "安全工程", "安全管理", "消防"),
        Rule(AppIcons.Outlined.LocalActivity, "第二课堂", "素质拓展"),
        Rule(AppIcons.Outlined.Schedule, "时间管理", "生涯规划"),
        Rule(AppIcons.Outlined.Business, "职业素养", "就业指导", "职业"),
        Rule(AppIcons.Outlined.School, "入学教育", "新生", "军训"),
    )
    }

    private val angleBracketsRe = Regex("[《》〈〉<>]")
    private val parensContentRe = Regex("[（(][^）)]*[）)]")
    private val spacesRe = Regex("\\s+")

    /** 课名 → 图标；未收录返回 null（调用方降级首字）。 */
    fun iconFor(courseName: String): ImageVector? {
        val name = normalize(courseName)
        if (name.isEmpty()) return null
        for (rule in rules) {
            for (keyword in rule.keywords) {
                if (name.contains(keyword)) return rule.icon
            }
        }
        return null
    }

    /** 去掉书名号 / 括号注释 / 空白，避免「高等数学（上）」这种被括号内容干扰。 */
    private fun normalize(raw: String): String {
        var s = raw.trim()
        s = angleBracketsRe.replace(s, "")
        s = parensContentRe.replace(s, "")
        s = spacesRe.replace(s, "")
        return s
    }
}
