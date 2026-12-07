package com.trilink.app.ble

internal data class ChipModelEntry(
    val brand: String,
    val model: String,
    val chip: String,
    val chipVendor: String,
    val bluetoothVersion: String,
    val codecs: String,
    val features: String,
    val credibility: String,
    val source: String?,
)

internal data class ChipSpec(
    val name: String,
    val vendor: String,
    val positioning: String,
    val bluetoothVersion: String,
    val cpu: String,
    val codecs: String,
    val anc: String,
    val features: String,
    val representatives: String,
)

internal data class ChipMatch(
    val model: ChipModelEntry,
    val spec: ChipSpec?,
)

/**
 * Static product catalogue distilled from the supplied headphone SoC database.
 *
 * The catalogue is product metadata, not protocol data: it never parses radio bytes, so it stays
 * on the Kotlin side while the advertisement itself is still decoded by the Rust core.
 */
internal object ChipCatalog {
    private val brandAliases =
        listOf(
            "小米" to "xiaomi",
            "红米" to "redmi",
            "华为" to "huawei",
            "三星" to "samsung",
            "苹果" to "apple",
        )

    private val extraAliases =
        mapOf(            "REDMI 头戴降噪耳机（Neo）" to
                listOf("Redmi Headphones Neo", "Redmi Headphones (Neo)"),
            "小米 Buds 5" to listOf("Xiaomi Buds 5", "Mi Buds 5"),
            "小米 Buds 5 Pro" to listOf("Xiaomi Buds 5 Pro", "Mi Buds 5 Pro"),
            "小米 Buds 4 Pro" to listOf("Xiaomi Buds 4 Pro", "Mi Buds 4 Pro"),
            "小米 Buds 6" to listOf("Xiaomi Buds 6", "Mi Buds 6"),
            "小米 Air 5" to listOf("Xiaomi Air 5", "Mi Air 5"),
            "小米 Air 2 SE" to listOf("Xiaomi Air 2 SE", "Mi Air 2 SE"),
            "小米蓝牙耳机 Air 2s" to
                listOf("Xiaomi Air 2s", "Mi Air 2s", "Xiaomi Air 2 S", "Mi Air 2 S"),
            "小米真无线蓝牙耳机 Air 2 Pro" to listOf("Xiaomi Air 2 Pro", "Mi Air 2 Pro"),
            "REDMI Buds 8 青春版" to listOf("Redmi Buds 8 Lite", "Redmi Buds 8 Youth"),
            "Enco Air 灵动版" to listOf("Enco Air Lingdong", "Enco Air Dynamic"),
            "Enco Air4 新声版" to listOf("Enco Air4 New Sound"),
            "vivo 头戴降噪耳机" to
                listOf("vivo Headphones", "vivo Headphone", "vivo Noise Cancelling Headphones"),
            "FreeBuds Pro（2020）" to listOf("FreeBuds Pro", "HUAWEI FreeBuds Pro"),
            "AirPods（第一代）" to listOf("AirPods", "AirPods 1", "AirPods (1st generation)"),
            "AirPods（第二代）" to listOf("AirPods 2", "AirPods (2nd generation)"),
            "AirPods（第三代）" to listOf("AirPods 3", "AirPods (3rd generation)"),
            "AirPods 4（支持主动降噪）" to listOf("AirPods 4 ANC", "AirPods 4 with ANC"),
            "AirPods Pro（第一代）" to
                listOf("AirPods Pro", "AirPods Pro 1", "AirPods Pro (1st generation)"),
            "AirPods Max（USB-C）" to listOf("AirPods Max USB-C", "AirPods Max USB C"),
            "Galaxy Buds" to listOf("Samsung Galaxy Buds"),
            "Galaxy Buds+" to listOf("Galaxy Buds Plus", "Samsung Galaxy Buds+"),
        )

    /** Product-level hints for entries whose exact SoC suffix was never published. */
    private val chipFamilyHints =
        mapOf(
            "ab1565" to "络达 AB1565AM",
        )

    private val modelRows =
        """
        |小米/Redmi|REDMI 头戴降噪耳机（Neo）|未公开|未公开|5.4|SBC / AAC|42dB主动降噪；40mm镀钛动圈；72h续航；USB Audio|官方规格（芯片未公开）|https://www.mi.com/prod/redmi-headphones-neo/specs
        |小米/Redmi|Redmi AirDots 3 Pro|络达 AB1565AM|络达Airoha（联发科系）|5.2|SBC / AAC|35dB混合主动降噪；9mm动圈；无线充电盒|拆解/评测确认|https://soomal.cc/posts/10100009490/
        |小米/Redmi|小米 Buds 5|高通 QCC3081|高通|5.4|SBC / AAC / aptX Adaptive / aptX Lossless / LC3|半入耳舒适降噪；哈曼AudioEFX调音；独立空间音频|小米官方FAQ|https://www.mi.com/hk/support/faq/details/KA-240834/
        |小米/Redmi|Redmi Buds 5 Pro|络达（具体型号未公开，AB1565系列）|络达Airoha|5.3|SBC / AAC / LHDC 5.0 / LC3（国际版LDAC）|52dB自适应降噪；圈瓷同轴双单元；49ms低延迟|供应链拆解（潮电智库）|http://www.shoujibao.cn/mobile/21-1319-339131-1.html
        |小米/Redmi|小米蓝牙耳机 Air 2s|恒玄 WT230（定制版BES2300IZ）|恒玄BES|5.0|SBC / AAC / LHDC 3.0|半入耳无主动降噪；无线充电盒；双麦ENC|我爱音频网拆解|https://www.52audio.com/archives/41952.html
        |小米/Redmi|小米 Buds 4 Pro|恒玄 BES2600YP|恒玄BES|5.3|SBC / AAC / LHDC 4.0 / LC3|48dB降噪；独立空间音频+动态头部追踪；12nm旗舰平台|券商研报（东吴证券）|https://pdf.dfcfw.com/pdf/H3_AP202406121635988538_1.PDF
        |小米/Redmi|REDMI Buds 8|恒玄 BES2710IHC-6Z|恒玄BES|5.4|SBC / AAC / LHDC|50dB/4kHz宽频降噪；11mm动圈；44h续航|小米官方FAQ|https://www.mi.com/global/support/faq/details/KA-705042/
        |小米/Redmi|小米 Air 2 SE|恒玄 BES2300|恒玄BES|5.0|SBC / AAC|半入耳无主动降噪；14.2mm动圈|我爱音频网拆解|https://www.52audio.com/archives/44219.html
        |小米/Redmi|REDMI Buds 8 Pro|未公开|未公开|5.4|SBC / AAC / LDAC / MIHC 2.0 / LC3|55dB/5kHz无级降噪；双DAC圈瓷三单元；杜比音效+头部追踪|官方规格（芯片未公开）|https://www.mi.com/prod/redmi-buds-8-pro
        |小米/Redmi|小米 Buds 5 Pro|高通 QCC7228（骁龙S7；Wi-Fi版为S7 Pro）|高通|5.4|SBC / AAC / aptX Adaptive / aptX Lossless / LC3|双功放三单元；Wi-Fi版无损传输2.1Mbps；哈曼调音|小米官方FAQ|https://www.mi.com/my/support/faq/details/KA-539440/
        |小米/Redmi|小米 Air 5|未公开|未公开|—|—|双单元；自适应智能降噪；三麦AI通话降噪|官方产品页（芯片未公开）|https://www.mi.com/shop/buy/detail?product_id=25300
        |小米/Redmi|REDMI Buds 8S|未公开|未公开|—|—|半入耳11mm动圈；舒适降噪；40h续航|官方微博（芯片未公开）|https://m.weibo.cn/detail/5345887648747339
        |小米/Redmi|Redmi Buds 3|高通 QCC3040|高通|5.2|SBC / AAC / aptX Adaptive|半入耳无主动降噪；cVc通话降噪；12mm动圈|小米官方FAQ|http://www.mi.com/hk/support/faq/details/KA-05176/
        |小米/Redmi|小米 Buds 6|高通 QCC3091|高通|5.4|SBC / AAC / LC3（支持LE Audio）|半入耳降噪；LE Audio低功耗音频|小米官方FAQ|https://www.mi.com/global/support/faq/details/KA-703593/
        |小米/Redmi|REDMI Buds 8 青春版|未公开|未公开|5.4|SBC / AAC|42dB混合降噪；12.4mm镀钛单元；双设备连接|官方规格（芯片未公开）|http://www.mi.com/prod/redmi-buds-8-lite
        |小米/Redmi|小米真无线蓝牙耳机 Air 2 Pro|恒玄 BES2300YP|恒玄BES|5.0|SBC / AAC / LHDC|混合主动降噪；12mm LCP振膜；无线充电盒|我爱音频网拆解|https://www.52audio.com/archives/59626.html
        |小米/Redmi|REDMI Buds 6 Pro|未公开|未公开|5.3|SBC / AAC / LHDC / MIHC / LC3（国际版LDAC）|55dB无级动态降噪；圈瓷同轴三单元；空间音频+头部追踪|官方规格（芯片未公开）|https://m.mi.com/commodity/detail/20796
        |小米/Redmi|Redmi AirDots 3|高通 QCC3040|高通|5.2|SBC / AAC / aptX Adaptive|动圈+动铁圈铁混合；无主动降噪|官方FAQ/拆解|https://www.mi.com/in/product/redmi-earbuds-3-pro/
        |OPPO|Enco Air4 Pro|恒玄（具体型号未公开）|恒玄BES|5.4|SBC / AAC / LHDC 5.0|49dB/4kHz降噪；12.4mm镀钛动圈；44h续航|供应链拆解（潮电智库）|https://m.10100.com/article/1768951
        |OPPO|Enco Air5|未公开|未公开|—|—|半入耳舒适降噪；Air系列新一代|官方产品（芯片未公开）|
        |OPPO|Enco X2|恒玄 BES2600YP|恒玄BES|5.2|SBC / AAC / LHDC 4.0 / LDAC（固件更新支持）|45dB降噪；同轴双单元（动圈+平面振膜）；丹拿共调|我爱音频网|https://www.52audio.com/archives/146374.html
        |OPPO|Enco Air4|未公开|未公开|5.4|SBC / AAC|半入耳降噪；43h续航|官方产品（芯片未公开）|
        |OPPO|Enco W31|恒玄 BES2300系列|恒玄BES|5.0|SBC / AAC|双动圈单元；无主动降噪；94ms低延迟|券商研报（申港证券）|https://pdf.dfcfw.com/pdf/H3_AP202204061557551243_1.pdf
        |OPPO|Enco Air|络达 AB1562M|络达Airoha|5.2|SBC / AAC|半入耳无主动降噪；三麦通话降噪；12mm动圈|我爱音频网拆解|https://post.smzdm.com/p/aox9nnzm/
        |OPPO|Enco X|恒玄 BES2500Y|恒玄BES|5.2|SBC / AAC / LHDC|35dB降噪；同轴双单元（动圈+平面振膜）；丹拿共调|我爱音频网拆解|https://www.52audio.com/archives/60590.html
        |OPPO|Enco Free3|恒玄（具体型号未公开）|恒玄BES|5.3|SBC / AAC / LDAC|49dB降噪；竹纤维振膜；空间音频|恒玄官方确认（中电网）|https://m.eccn.com/theme/ysubject/wearable/kaleidoscope/details/2023032711574360.html
        |OPPO|Enco Air 灵动版|恒玄 BES2500IUC|恒玄BES|5.2|SBC / AAC|豆式入耳；无主动降噪；AI通话降噪|我爱音频网拆解|https://www.52audio.com/archives/81534.html
        |OPPO|Enco X4|恒玄 BES2810ZP（非官方公布，据Soomal）|恒玄BES|6.1|SBC / AAC / LHDC（含Lossless）/ LC3|第四代丹拿共研同轴双单元；双DAC分频；不支持LDAC|Soomal评测|http://m.toutiao.com/group/7709030681401180710/
        |OPPO|Enco Free4|恒玄 BES2710Z|恒玄BES|5.4|SBC / AAC / LHDC 5.0|双DAC；主动降噪|我爱音频网拆解|https://www.52audio.com/archives/249119.html
        |OnePlus/一加|OnePlus Buds 4|恒玄 BES2710Z|恒玄BES|5.4|SBC / AAC / LHDC 5.0|双DAC；11mm低音单元+6mm高音单元；55dB自适应降噪|主控为用户补充，待拆解核实；产品规格来自一加官方|https://www.oneplus.com/lv/oneplus-buds-4/specs
        |OPPO|Enco X3|恒玄 BES2700系列|恒玄BES|5.4|SBC / AAC / LHDC 5.0（无损1Mbps）|50dB自适应降噪；双DAC+三麦；骨声纹识别|外媒（Notebookcheck）|https://www.notebookcheck.net/OPPO-Enco-X3-earbuds-officially-revealed-with-wireless-charging-lossless-audio-ANC-and-IP55-rating.904791.0.html
        |OPPO|Enco Air5 Pro|物奇 WQ7035AX-B|物奇微WUQI|6.0|SBC / AAC / LC3|旗舰降噪；12mm镀钛动圈；Auracast广播音频|我爱音频网拆解|https://www.52audio.com/archives/275788.html
        |OPPO|Enco Air5s|物奇 WQ7035AX-B|物奇微WUQI|6.0|SBC / AAC / LC3|OPPO首款半入耳降噪；自适应Hybrid ANC|我爱音频网拆解|https://m.weibo.cn/detail/5320549393761054
        |OPPO|Enco Air4i|恒玄 BES2710IUC|恒玄BES|5.4|SBC / AAC|无主动降噪；54h续航；12.4mm动圈；双设备连接|拆解（启芯微转载）|http://www.qxwrf.com/newsshow.asp?showidd=506&classid=002
        |OPPO|Enco Air4 新声版|未公开|未公开|5.4|SBC / AAC|入门半入耳；长续航|官方产品（芯片未公开）|
        |OPPO|Enco W51|恒玄 BES2300YP|恒玄BES|5.0|SBC / AAC|35dB主动降噪；三麦通话降噪；无线充电盒|我爱音频网/EEWorld|https://m.eeworld.com.cn/hisic/507241.html
        |vivo|TWS 4|高通第二代S3音频平台（QCC3072）|高通|5.4|LDAC / aptX Adaptive / AAC / SBC / LC3|55dB/5kHz降噪；陶瓷钨原声振膜；骁龙畅听|vivo官方参数|https://www.vivo.com.cn/vivo/param/vivotws4
        |vivo|TWS 3e|未公开|未公开|5.3|AAC / SBC|入门主动降噪；长续航|官方产品（芯片未公开）|
        |vivo|TWS Air Pro|未公开|未公开|—|AAC / SBC|vivo首款半入耳主动降噪；14.2mm动圈|官方产品（芯片未公开）|
        |vivo|TWS 3|高通第一代S3音频平台（QCC3071）|高通|5.3|aptX Adaptive / AAC / SBC / LC3|旗舰降噪；12.2mm超宽频单元；骁龙畅听|vivo官方对比表|https://kefu.vivo.com.cn/robot/imgmsgData/e2ce7877256f4c66b87fad7a23bc22de/index_1.html
        |vivo|TWS 3 Pro|高通 S5（QCC5171）+ 独立Hi-Fi音频芯片|高通|5.3|aptX Lossless / aptX Adaptive / AAC / SBC / LC3|双芯降噪；体温监测；空间音频+头部追踪；无线无损|我爱音频网拆解|https://www.52audio.com/archives/151843.html
        |vivo|TWS Air|恒玄 BES2500IU|恒玄BES|5.2|AAC / SBC|半入耳无主动降噪；14.2mm生物碳纤维振膜；双麦AI降噪|我爱音频网拆解|https://www.52audio.com/archives/123214.html
        |vivo|TWS 2e|未公开|未公开|5.2|AAC / SBC|入耳式无主动降噪；DeepX音效|官方产品（芯片未公开）|
        |vivo|TWS 2|高通 QCC3046|高通|5.2|aptX Adaptive / AAC / SBC|40dB自适应主动降噪；三麦通话降噪；压感操控|我爱音频网拆解|https://www.52audio.com/archives/81647.html
        |vivo|TWS Neo|高通 QCC3046|高通|5.2|aptX Adaptive / AAC / SBC|半入耳无主动降噪；14.2mm动圈；88ms低延迟|我爱音频网拆解/vivo官方|https://kefu.vivo.com.cn/robot/imgmsgData/e2ce7877256f4c66b87fad7a23bc22de/index_1.html
        |vivo|TWS 5 Pro|恒玄 BES2720HP + 凌云CS42L42独立DAC|恒玄BES + Cirrus Logic|5.4|LDAC / AAC / SBC / LC3（Wi-Fi无损）|Wi-Fi无损传输至高4.6Mbps；楼氏定制圈铁；旗舰降噪|我爱音频网拆解|https://www.52audio.com/archives/284047.html
        |vivo|vivo 头戴降噪耳机|恒玄 BES2710Y-8X|恒玄BES|5.4|AAC / SBC / LDAC|58dB降噪；75h续航；空间音频；Hi-Res双金标|vivo官方参数|https://www.vivo.com.cn/vivo/param/vivoheadphones
        |vivo|TWS 5e|未公开|未公开|—|—|入门长续航款|官方产品（芯片未公开）|
        |vivo|TWS 5i|未公开|未公开|5.4|AAC / SBC / LC3|50h续航；AI通话降噪；多设备双连接|vivo商城参数（芯片未公开）|
        |vivo|TWS 5|恒玄 BES2710Y|恒玄BES|5.4|LHDC 5.0 / LDAC / AAC / SBC / LC3|60dB/5.5kHz降噪；跨生态三连接；DeepX 4.0|vivo官方参数|https://www.vivo.com.cn/vivo/param/vivotws5
        |vivo|TWS Air3 Pro|杰理 JL7096D|杰理科技|6.0|AAC / SBC / LC3|50dB半入耳自适应降噪；47h续航；超低延迟|杰理官方/电子发烧友|https://www.elecfans.com/d/6802552.html
        |vivo|TWS Air3|未公开|未公开|6.0|AAC / SBC / LC3|半入耳无主动降噪；3.6g超轻；45h续航；44ms低延迟|vivo商城参数（芯片未公开）|https://shop.vivo.com.cn/wap/product/10010968?spuId=10010968&skuId=138366
        |vivo|TWS 3i|未公开|未公开|5.3|AAC / SBC / LC3|无主动降噪；45h续航；55ms全链路低延迟|vivo商城参数（芯片未公开）|https://shop.vivo.com.cn/wap/product/10009874?skuId=133951
        |华为|FreeBuds Pro（2020）|麒麟 A1|海思 HiSilicon|5.2|SBC / AAC / L2HC|智慧动态降噪；11mm动圈；双设备连接|发布会资料（智东西）|https://m.toutiao.com/group/7304694082016657961/
        |华为|FreeBuds Pro 2|恒玄 BES2700YP|恒玄BES|5.3|SBC / AAC / LDAC / L2HC 2.0|47dB三麦主动降噪；帝瓦雷联合调音；同轴双单元|我爱音频网拆解|https://post.smzdm.com/p/allgngqo/
        |华为|FreeBuds Pro 3|麒麟 A2|海思 HiSilicon|5.3 + 星闪|SBC / AAC / LDAC / L2HC 3.0|智慧动态降噪3.0；1.5Mbps无損；超感知原声双单元|官方发布会（环球网）|https://tech.huanqiu.com/article/4EgZ3QeuMal
        |华为|FreeBuds Pro 4|麒麟 A2|海思 HiSilicon|5.2 + 星闪|SBC / AAC / LDAC / L2HC 4.0|2.3Mbps无损；双向静谧通话（骨传导麦）；智慧动态降噪|华为官方+央广网|http://tech.cnr.cn/techph/20241204/t20241204_526998144.shtml
        |华为|FreeBuds Pro 5|麒麟 A3|海思 HiSilicon|6.0 + 星闪E2.0|SBC / AAC / LDAC / L2HC 5.0|4.6Mbps母带级无损；双擎AI感知降噪；双DSP+双DAC|华为官方规格|https://consumer.huawei.com/cn/headphones/freebuds-pro-5/specs/
        |华为|FreeBuds 5|芯片未公开|—|5.2|SBC / AAC / LDAC / L2HC|半入耳舒适降噪；11mm双磁路动圈；HWA+Hi-Res双金标|华为官方（不披露芯片型号）|https://consumer.huawei.com/cn/support/content/zh-cn15946606/
        |华为|FreeBuds 6|麒麟 A2|海思 HiSilicon|5.2|SBC / AAC / LDAC / L2HC 4.0|半开放双单元；2.3Mbps无损；双向静谧通话|华为官方+央广网|http://tech.cnr.cn/techph/20250320/t20250320_527107285.shtml
        |华为|FreeBuds 6i|芯片未公开|—|5.3|SBC / AAC / LDAC / L2HC 2.0|智慧动态降噪3.0；三麦；11mm四磁动圈|华为官方规格（不披露芯片）|https://consumer.huawei.com/cn/headphones/freebuds6i/specs/
        |华为|FreeClip|物奇 WQ7036AX|物奇微 WUQI|约5.3（未标注）|SBC / AAC|开放式耳夹；AI DNN通话降噪；10.8mm双磁路单元|36氪（引用拆解报告）|https://36kr.com/p/4011003759448196
        |华为|FreeClip 2|麒麟 A3（自研第三代音频芯片，含NPU）|海思 HiSilicon|6.0 + 星闪E2.0|SBC / AAC / L2HC（部分需星闪）|NPU算力提升10倍；双振膜双擎单元；星闪音频|华为官方|https://consumer.huawei.com/cn/headphones/freeclip2/
        |华为|FreeBuds Studio|麒麟 A1|海思 HiSilicon|5.1|SBC / AAC / LDAC|头戴式；自适应主动降噪；40mm动圈|官方发布会/Wikipedia|http://www.shturl.cc/bd72748d3a5b2a490fbc9f9b4227a08f
        |华为|FreeBuds 2 Pro|恒玄 BES2300|恒玄BES|5.0|SBC / AAC|骨声纹识别；无线充电盒；无主动降噪|我爱音频网拆解|https://www.52audio.com/archives/13355.html
        |苹果|AirPods（第一代）|Apple W1|苹果自研|4.2|SBC / AAC|无主动降噪；光学+加速度双传感器；W1低功耗快速配对|苹果官方|https://www.apple.com.cn/airpods/compare/
        |苹果|AirPods（第二代）|Apple H1|苹果自研|5.0|SBC / AAC|无主动降噪；嘿Siri语音唤醒；游戏低延迟|苹果官方对比页|https://www.apple.com.cn/airpods/compare/?modelList=airpods-pro,airpods-2nd-gen
        |苹果|AirPods（第三代）|Apple H1|苹果自研|5.0|SBC / AAC|无主动降噪；空间音频+动态头部追踪；自适应EQ|苹果官方|https://www.apple.com.cn/airpods/compare/
        |苹果|AirPods 4|Apple H2|苹果自研|5.3|SBC / AAC|无主动降噪版本；个性化空间音频；语音突显|苹果官方|https://www.apple.com.cn/airpods/compare/
        |苹果|AirPods 4（支持主动降噪）|Apple H2|苹果自研|5.3|SBC / AAC|半入耳主动降噪；通透模式；对话感知|苹果官方对比页|https://www.apple.com.cn/airpods/compare/?modelList=airpods-max,airpods-4-anc
        |苹果|AirPods 5|Apple H2|苹果自研|未公开|SBC / AAC|开放式主动降噪（较上代提升50%）；新一代自适应EQ；实时翻译|苹果官方新闻稿/规格页|https://www.apple.com.cn/newsroom/2026/09/apple-introduces-airpods-5/
        |苹果|AirPods Pro（第一代）|Apple H1|苹果自研|5.0|SBC / AAC|入耳式主动降噪；通透模式；力度感应操控|苹果官方|https://www.apple.com.cn/airpods/compare/
        |苹果|AirPods Pro 2|Apple H2|苹果自研|5.3|SBC / AAC|降噪较上代2倍；自适应音频；对话感知；助听功能|苹果官方规格|https://www.apple.com.cn/shop/product/fqd83ch/a
        |苹果|AirPods Pro 3|Apple H2|苹果自研|未公开|SBC / AAC|降噪较上代2倍；心率传感（PPG）；IP57；8小时续航|苹果官方规格页|https://support.apple.com/zh-cn/125135
        |苹果|AirPods Max|Apple H1 ×2（双侧耳罩）|苹果自研|5.0|SBC / AAC|头戴式Pro级降噪；空间音频；数码旋钮|苹果官方新闻稿|https://www.apple.com.cn/newsroom/2020/12/apple-introduces-airpods-max-the-magic-of-airpods-in-a-stunning-over-ear-design/
        |苹果|AirPods Max（USB-C）|Apple H1 ×2（双侧耳罩）|苹果自研|5.0（USB-C可无损）|SBC / AAC / USB-C无损|Pro级降噪；USB-C有线无损；个性化空间音频|苹果官方规格|https://support.apple.com/zh-cn/121205
        |三星|Galaxy Buds|博通 BCM43014|博通 Broadcom|5.0|SBC / AAC / SSC|无主动降噪；AKG调音；InConcert双耳同步|博通官方新闻稿|https://investors.broadcom.com/news-releases/news-release-details/broadcom-wireless-audio-chip-powers-samsung-galaxy-buds-0
        |三星|Galaxy Buds+|博通 BCM43015|博通 Broadcom|5.0|SBC / AAC / SSC|无主动降噪；双单元；续航提升|我爱音频网拆解|https://m.smzdm.com/post/ju/adzo5xe/
        |三星|Galaxy Buds Live|博通 BCM43015 + 恒玄 BES3008（ANC）|博通 + 恒玄|5.0|SBC / AAC / SSC|开放式主动降噪（双芯方案）；AKG调音|券商研报（华福证券）|https://pdf.dfcfw.com/pdf/H3_AP202406121635988538_1.PDF
        |三星|Galaxy Buds Pro|三星 SiP 封装系统级芯片|三星自研|5.1|SBC / AAC / SSC|主动降噪；360音频；IPX7|券商研报（华福证券）|https://pdf.dfcfw.com/pdf/H3_AP202406121635988538_1.PDF
        |三星|Galaxy Buds2|恒玄 BES2500ZP + 三星 MUB01（电源管理）|恒玄/三星|5.2|SBC / AAC / SSC|主动降噪；360音频；三麦通话|我爱音频网拆解（EDN转载）|https://www.ednchina.com/tag/uwbbtzigbee/index_47.html
        |三星|Galaxy Buds2 Pro|恒玄 BES2700YP|恒玄BES|5.3|SBC / AAC / SSC（24bit）|智能ANC；同轴双单元；360音频录音|我爱音频网拆解|https://www.52audio.com/archives/144681.html
        |三星|Galaxy Buds FE|芯片未公开|—|5.2|SBC / AAC / SSC|主动降噪；单动圈；30小时续航|三星官方规格（不披露芯片）|https://www.samsung.com/my/business/audio-sound/galaxy-buds/galaxy-buds-fe-graphite-sm-r400nzaaxme/
        |三星|Galaxy Buds3|恒玄 BES2700|恒玄BES|5.4|SBC / AAC / SSC / SSC-UHQ（24bit/96kHz）|主动降噪；刀锋灯设计；双单元|恒玄官方确认（IT之家）|https://cloud.tencent.cn/developer/news/1603532
        |三星|Galaxy Buds3 Pro|恒玄 BES2800|恒玄BES|5.4|SBC / AAC / SSC / SSC-UHQ / LC3|自适应ANC；平面高音+双功放；Galaxy AI实时翻译|恒玄官方确认（IT之家）|https://cloud.tencent.cn/developer/news/1603532
        |三星|Galaxy Buds3 FE|芯片未公开|—|5.4|SBC / AAC / SSC|主动降噪；空间音频；Galaxy AI|三星官方/GSMArena|https://m.gsmarena.com/samsung_galaxy_buds3_fe_announced_with_spatial_audio_galaxy_ai_and_up_to_30_hours_of_battery_life-news-69092.php
        |三星|Galaxy Buds4|芯片未公开|—|6.1|SBC / AAC / SSC / SSC-UHQ（24bit/96kHz）/ LC3|开放式佩戴；自适应ANC；双设备连接|三星官方规格|https://www.samsung.com/sec/buds/galaxy-buds/galaxy-buds4/specs/
        |三星|Galaxy Buds4 Pro|芯片未公开（Yole已有拆解，型号未公开）|—|6.1|SBC / AAC / SSC / SSC-UHQ（24bit/96kHz）/ LC3|双路扬声器+双功放；增强ANC；6麦DNN通话|三星官方规格|https://www.samsung.com.cn/audio-sound/galaxy-buds/galaxy-buds4-pro-black-sm-r640nzkachc/
        |索尼|WF-1000XM3|络达(联发科) MT2811 + 索尼 QN1e|络达/索尼|未公开|SBC / AAC / LDAC|双反馈主动降噪；6mm动圈；DSEE HX|媒体拆解/券商研报|http://m.toutiao.com/group/6769927685251531268/
        |索尼|WF-1000XM4|索尼 V1 + 络达(联发科)主控|索尼/络达|未公开|SBC / AAC / LDAC|V1集成处理器降噪；6mm动圈；IPX4|ERNW安全报告（三易生活）；索尼官方|http://news.qq.com/rain/a/20250630A08BX500
        |索尼|WF-1000XM5|索尼 V2 + QN2e + 络达(联发科)主控|索尼/络达|未公开|SBC / AAC / LDAC / LC3|双芯降噪；6麦；8.4mm驱动单元X；自适应声音控制|索尼官方新闻稿 + ERNW报告|https://www.sony.com.cn/content/sonyportal/zh-cn/cms/newscenter/product/2023/20230724-1.html
        |索尼|WF-1000XM6|索尼 V2 + QN3e；络达 MT2833（SiP GSBR-005）|索尼/络达|未公开|SBC / AAC / LDAC|QN3e运算速度为QN2e的3倍；多麦ANC；SiP集成|IT之家（引用拆解）|http://m.toutiao.com/group/7665670309383176704/
        |索尼|LinkBuds S|索尼 V1 + 络达(联发科)主控|索尼/络达|未公开|SBC / AAC / LDAC|自适应ANC；4.8g轻量；智能免摘|ERNW报告；索尼官方|http://news.qq.com/rain/a/20250630A08BX500
        |索尼|WF-C510|络达(联发科)主控（型号未公开）|络达/联发科|未公开|SBC / AAC|无主动降噪；环境声模式；轻量入耳|ERNW安全报告（三易生活）|http://news.qq.com/rain/a/20250630A08BX500
        |索尼|WH-1000XM4（头戴）|联发科 MT2811 + 索尼 QN1|联发科/索尼|未公开|SBC / AAC / LDAC|QN1集成DAC/耳放；40mm LCP振膜；自适应降噪|Soomal测评（引用拆解）|http://m.toutiao.com/group/7037452111944745509/
        |Bose|QuietComfort Earbuds II|高通 QCC5171（S5一代）+ ADI降噪IC|高通/ADI|5.3|SBC / AAC / aptX Adaptive|CustomTune耳内音场调校；4麦降噪|我爱音频网拆解|https://www.52audio.com/archives/137409.html
        |Bose|QuietComfort Ultra Earbuds|高通 QCC5181（S5二代）+ ADI降噪IC|高通/ADI|5.3|SBC / AAC / aptX Adaptive（含无损）|沉浸空间音频；CustomTune；8麦|EDN（引用我爱音频网拆解）|https://www.ednchina.com/technews/27226.html
        |Bose|QuietComfort Ultra Earbuds II|高通 QCC5181（S5二代）|高通|5.3|SBC / AAC / aptX Adaptive|升级自适应消噪；无线充电；8麦|我爱音频网拆解 + Bose官方|https://www.52audio.com/archives/263737.html
        |Bose|QuietComfort Earbuds（2024）|络达(联发科)主控（型号未公开）|络达/联发科|未公开|SBC / AAC|主动降噪；通透模式|ERNW安全报告（三易生活）|http://news.qq.com/rain/a/20250630A08BX500
        |森海塞尔|MOMENTUM True Wireless 2|高通 QCC5121|高通|5.1|SBC / AAC / aptX|7mm TrueResponse动圈；主动降噪|高通官方访谈 + TechInsights拆解|https://www.qualcomm.com/news/onq/2020/05/shaping-future-sound-sennheiser
        |森海塞尔|MOMENTUM True Wireless 3|高通平台（aptX Adaptive，型号未公开）|高通|5.2|SBC / AAC / aptX / aptX Adaptive|自适应ANC；7mm动圈；IPX4|森海塞尔官方规格|https://global.sennheiser-hearing.com/products/momentum-true-wireless-3
        |森海塞尔|MOMENTUM True Wireless 4|高通 S5 Gen2 平台（QCC518x）|高通|5.4|SBC / AAC / aptX / aptX Adaptive / Lossless / LC3|Auracast广播；20ms低延迟；自适应ANC|森海塞尔官方新闻稿|https://newsroom.sennheiser.com/all-4-one-and-one-4-all-rz66em
        |拜雅|Free BYRD|高通平台（aptX Adaptive + cVc，型号未公开）|高通|5.2|SBC / AAC / aptX Adaptive|主动降噪；11小时续航；内置Alexa|拜雅官方规格|https://global.beyerdynamic.com/p/free-byrd-black
        |拜雅|Amiron 300|络达(联发科)主控（型号未公开）|络达/联发科|未公开|未公开|入耳式主动降噪真无线|ERNW安全报告（三易生活）|http://news.qq.com/rain/a/20250630A08BX500
        |拜雅|AMIRON 100|物奇 WQ7034系列|物奇微 WUQI|未公开|未公开|主动降噪+通透；10mm动圈；三麦通话|物奇官方新闻|https://www.wuqi-micro.com/about-wuqi/news-and-events/newss/60.html
        |soundcore|Liberty 4 NC|物奇 WQ7034AX|物奇微 WUQI|5.3|SBC / AAC / LDAC|自适应ANC；11mm动圈；3麦通话|我爱音频网拆解|https://www.52audio.com/archives/1793428290502.html
        |soundcore|Liberty 4 Pro|芯片未公开|—|5.3|SBC / AAC / LDAC|7传感器自适应ANC3.0；同轴双单元；充电盒触屏|声阔官方规格（不披露芯片）|https://www.soundcore.com/au/products/a3954-liberty-4-pro-tws-earbuds
        |soundcore|Liberty 5 Pro|安克 Thus A1 + 恒玄 BES2700Y|安克/恒玄|未公开|SBC / AAC / LDAC|ANC4.0；10传感器通话；吉尼斯通话纪录；20+离线语音指令|我爱音频网拆解 + 安克发布|https://www.52audio.com/archives/288104.html
        |soundcore|Liberty 5 Pro Max|安克 Thus A1 + 恒玄 BES2700Y|安克/恒玄|未公开|SBC / AAC / LDAC|同Pro；充电盒AMOLED屏 + AI会议记录|安克官方博客|https://www.soundcore.com/blogs/earbuds/what-is-anker-thus
        |漫步者|NeoBuds Pro|恒玄 BES2300YP|恒玄BES|未公开|SBC / LDAC / LHDC|圈铁（楼氏动铁+10mm动圈）；42dB ANC；数字分频|Soomal测评|https://soomal.cc/posts/10100009909/
        |漫步者|NeoBuds Pro 2|恒玄 BES2700YP|恒玄BES|5.3|SBC / AAC / LDAC / LHDC5|-50dB超广域降噪；192kHz；空间音频|Soomal测评 + 什么值得买|https://soomal.cc/posts/10100009909/
        |漫步者|NeoBuds Pro 5|芯片未公开（已拆解，型号未获取）|—|未公开|未公开|1圈2楼氏动铁；宽频自适应降噪；30周年旗舰|我爱音频网新品报道|https://www.52audio.com/archives/1795397600968.html
        |漫步者|Lolli Pro 2|芯片未公开|—|未公开|SBC / AAC / LDAC|-45dB降噪；同轴双动圈；3麦AI通话|漫步者官方|https://cnweb.edifier.com/product/product-558.html
        |漫步者|花再 MiniBuds2|高通 QCC3056|高通|5.2|SBC / AAC / aptX / aptX Adaptive|半入耳；aptX Voice；89ms低延迟|我爱音频网拆解汇总|https://www.52audio.com/archives/146031.html
        |万魔|新降噪豆 EVO|芯片未公开|—|未公开|SBC / AAC / LDAC|42dB QuietMax降噪；圈铁；格莱美调音|1MORE官方 / TechPowerUp评测|https://www.techpowerup.com/review/1more-evo-active-noise-cancellation-tws-earphones/
        |万魔|圈铁主动降噪真无线（2019）|高通主控（TWS+，型号未公开）+ ADI ADAU1777|高通/ADI|未公开|SBC / AAC / aptX|40dB混合降噪；圈铁|我爱音频网拆解|https://www.52audio.com/archives/43642.html
        |万魔|ComfoBuds Mini|芯片未公开|—|未公开|SBC / AAC|40dB智能降噪；迷你豆式|1MORE官网|https://www.1more.com/categoryIndex.html
        |FIIL|CC Pro|络达 AB1565A|络达/联发科|5.2|SBC / AAC|39dB MAF智能调噪；3麦ENC|Soomal测评（引用拆解）|http://m.toutiao.com/group/7001090702327153160/
        |FIIL|CC Pro 2|芯片未公开|—|未公开|未公开|主动降噪；双麦通话降噪；Hi-Res认证|太平洋产品参数页|https://product.pconline.com.cn/earphone/fiil/1811199.html
        |FIIL|Key Pro|中科蓝讯 BT8952F（讯龙三代）|中科蓝讯|5.4|SBC / AAC / LC3|前馈/混合ANC；声加AI双麦通话；入耳/半入耳切换|启芯微（引用拆解）|http://www.qxwrf.com/newsshow.asp?showidd=500&classid=002
        |宝华韦健|Pi7 S2|高通平台（aptX Adaptive，型号未公开）|高通|5.0|SBC / AAC / aptX / aptX HD / aptX Adaptive|圈铁；自适应ANC；充电盒音频转发|B&W官方规格|https://www.bowerswilkins.com/zh-cn/product/wireless-earbuds/pi7-s2/FP43761P.html
        |宝华韦健|Pi8|高通新一代平台（S5 Gen2级，型号未公开）+ 独立DSP/DAC|高通|5.4|SBC / AAC / aptX Adaptive / aptX Lossless|12mm碳膜动圈；独立DAC绕过主控；充电盒转发|What Hi-Fi评测 + B&W官方|https://www.whathifi.com/reviews/bowers-and-wilkins-pi8
        |B&O|Beoplay EX|高通平台（aptX Adaptive，型号未公开）|高通|5.2|SBC / AAC / aptX Adaptive|9.2mm动圈；6麦混合ANC；玻璃触控|B&O官方规格|https://bang-olufsen.by/beoplay-ex
        |B&O|Beoplay Eleven|与 Beoplay EX 内部相同（iFixit拆解）；高通平台|高通|未公开|SBC / AAC / aptX Adaptive|升级ANC与麦克风；可换电池设计|iFixit拆解|https://tr.ifixit.com/News/107756/bang-and-olufsens-latest-earbuds-are-a-battery-repair-win
        |JBL|Tour Pro 3|络达 AB1585|络达/联发科|未公开|SBC / AAC / LDAC / LC3|圈铁；智能充电盒触屏+发射器；自适应ANC|나무위키（引用拆解）|https://namu.moe/w/JBL%20TOUR%20PRO%203
        |JBL|Live Buds 3|络达(联发科)主控（型号未公开）|络达/联发科|未公开|SBC / AAC / LDAC|智能充电盒触屏；自适应ANC|ERNW报告 + JBL官方|http://news.qq.com/rain/a/20250630A08BX500
        |JBL|Live Beam 3|芯片未公开|—|5.3|SBC / AAC / LDAC（Hi-Res Wireless）|1.45吋触屏充电盒；10mm动圈；自适应ANC|JBL官方规格|https://www.harmanaudio.com/jbl/LIVEBEAM3.html?dwvar_LIVEBEAM3_color=Black-GLOBAL-Current
        |JBL|Live Pro+|恒玄 BES2300YP|恒玄BES|未公开|SBC / AAC|混合ANC；智能环境音；3麦|我爱音频网拆解|https://www.52audio.com/archives/66975.html
        |JBL|Tune 225|恒玄 BES2300-HP|恒玄BES|未公开|SBC / AAC|无ANC；12mm动圈；实体按键|我爱音频网拆解|https://www.52audio.com/archives/54645.html
        |JBL|Endurance Race 2|络达(联发科)主控（型号未公开）|络达/联发科|未公开|未公开|运动型主动降噪真无线|ERNW安全报告（三易生活）|http://news.qq.com/rain/a/20250630A08BX500
        |Cleer|ARC 3 音弧（音乐/运动版）|高通 QCC5181（S5二代）|高通|未公开|SBC / AAC / LDAC / aptX Adaptive|开放式；骁龙畅听；杜比头部追踪|大数跨境（引用拆解）/ 腾讯新闻|https://cloud.tencent.com/developer/news/1295488
        |Cleer|ARC 3 降噪版|高通 QCC5181 + Greenwaves GAP9|高通/Greenwaves|未公开|SBC / AAC / LDAC / aptX Adaptive|开放式AI降噪-15dB；768kHz实时检测；杜比头部追踪|冠旭电子（Cleer母公司）|https://www.grandsun.com/xingyeguanzhu/715.html
        """.trimMargin()

    private val chipRows =
        """
        |恒玄 BES2300系列（含WT230/BES2300IZ、BES2300YP）|恒玄BES|入门～中端；28nm HKMG工艺|蓝牙5.0双模（兼容4.2）|双核Cortex-M4F @300MHz|SBC / AAC；LHDC（软件实现）|YP后缀支持混合主动降噪；IU/IZ无ANC|IBRT双路传输；语音唤醒；可外接心率/加速度传感器|小米Air 2s / Air 2 SE / Air 2 Pro；OPPO Enco W31 / W51
        |恒玄 BES2500系列（2500Y / 2500IU / 2500IUC / 2500ZP）|恒玄BES|主流走量；平均功耗<5mA|蓝牙5.2|双核Cortex-M33（Star）+超低功耗Sensor Hub|SBC / AAC；高端型号支持LHDC|Y/ZP支持主动降噪；IU系列无ANC|IBRT；512K SRAM；超低底噪|OPPO Enco X / Air灵动版；vivo TWS Air
        |恒玄 BES2600YP|恒玄BES|旗舰；超低功耗|蓝牙5.3双模+多点连接|双核ARM STAR-MC1 + Sensor Hub子系统|SBC / AAC / LHDC|开放式自适应降噪 + AI降噪|空间音频；语音唤醒；辅听功能|小米Buds 4 Pro；OPPO Enco X2
        |恒玄 BES2700系列（含2700IHC等）|恒玄BES|旗舰；12nm工艺|蓝牙5.3 / 5.4|多核CPU + DSP（部分带NPU）|SBC / AAC / LHDC 5.0 / LDAC / LC3|深度主动降噪（48～55dB级）|LE Audio；空间音频；高性能AI通话降噪|OPPO Enco X3（BES2700）
        |恒玄 BES2710系列（2710IHC / 2710IUC / 2710Y）|恒玄BES|新一代主流～旗舰|蓝牙5.4|多核CPU + DSP|SBC / AAC / LC3；Y支持LHDC Lossless / LDAC|IHC支持深度ANC；IUC无ANC|多设备连接（至高三连）；LE Audio|REDMI Buds 8；OPPO Enco Air4i；vivo TWS 5 / 头戴降噪耳机
        |恒玄 BES2720HP|恒玄BES|超旗舰；集成蓝牙+Wi-Fi|蓝牙5.4 + Wi-Fi|双核Cortex-M55 + Ethos-U55 NPU（可选）|高清蓝牙编码 + Wi-Fi无损音频|旗舰级主动降噪|Wi-Fi音频传输；端侧AI算力|vivo TWS 5 Pro
        |恒玄 BES2810ZP|恒玄BES|新旗舰；6nm工艺|蓝牙6.1|多核CPU + NPU|LHDC（含Lossless）/ LC3|旗舰级主动降噪|AI音频；LE Audio|OPPO Enco X4
        |络达 AB1562M|络达Airoha（联发科）|主流|蓝牙5.2|Cortex-M4 + DSP|SBC / AAC|无ANC；支持Passthrough|三麦克风通话降噪；超低功耗|OPPO Enco Air
        |络达 AB1565AM（AB1565x系列）|络达Airoha（联发科）|进阶旗舰|蓝牙5.3；可支持LE Audio|Cortex-M4 + HiFi mini DSP；内置4/8MB闪存|SBC / AAC；平台可支持LDAC / LHDC|Hybrid混合主动降噪|TWS多点连接；平均功耗约4mA|Redmi AirDots 3 Pro；Redmi Buds 5 Pro（同系列）
        |高通 QCC3040|高通|中端|蓝牙5.2|Kalimba DSP @120MHz|SBC / AAC / aptX / aptX Adaptive|硬件支持前馈/混合ANC（视产品实现）|TrueWireless Mirroring；第8代cVc双麦通话降噪|Redmi Buds 3；Redmi AirDots 3
        |高通 QCC3046|高通|中端；WLCSP超小封装|蓝牙5.2|Kalimba DSP @120MHz|SBC / AAC / aptX Adaptive|支持自适应主动降噪|TrueWireless Mirroring；aptX Adaptive首发平台|vivo TWS 2；vivo TWS Neo
        |高通 QCC3081 / QCC3091（S3系新品）|高通|新一代主流|蓝牙5.4|多核DSP|aptX Lossless / aptX Adaptive / LC3|自适应主动降噪|骁龙畅听；LE Audio|小米Buds 5；小米Buds 6
        |高通 S3音频平台（第一/二/三代，QCC3071/3072等）|高通|旗舰平台|蓝牙5.3 / 5.4|双DSP；第二代算力较上代+100%|aptX Adaptive；第三代支持aptX Lossless（24bit/48kHz）|自适应主动降噪|骁龙畅听；LDAC（产品实现）；低延迟游戏模式|vivo TWS 3；vivo TWS 4
        |高通 S5音频平台（QCC5171）|高通|旗舰|蓝牙5.3|双DSP；AI优化，算力较上代×2|aptX Lossless（16bit/44.1kHz）/ aptX Adaptive / LC3|自适应主动降噪|空间音频+动态头部追踪；第8代cVc；LE Audio|vivo TWS 3 Pro
        |高通 S7 / S7 Pro（QCC7228）|高通|超旗舰|蓝牙5.4（S7 Pro另集成微功耗Wi-Fi）|多核DSP + 传感器中心 + 微功耗AI引擎|aptX Lossless（24bit/48kHz）；至高96kHz高解析|旗舰级主动降噪|XPAN Wi-Fi音频扩展；端侧AI|小米Buds 5 Pro
        |物奇 WQ7035AX-B（WQ703X系列）|物奇微WUQI|高性价比旗舰|蓝牙BT/BLE 6.0双模|Open DSP开放生态|LC3；支持Auracast广播音频|自适应Hybrid ANC + 复杂上下行音频算法|发射功率15dBm / 接收灵敏度-99dBm；蓝牙多连接；超低功耗|OPPO Enco Air5 Pro；Enco Air5s
        |杰理 JL7096D|杰理科技|主流|蓝牙6.0（原生）|大内存优化设计|SBC / AAC / LC3|支持主动降噪（含半入耳方案）|超低延迟；低功耗；抗干扰连接|vivo TWS Air3 Pro
        |凌云 CS42L42（配套Codec，非主控）|Cirrus Logic|独立音频编解码器|—（有线接口芯片）|立体声DAC + 单声道ADC；121dB动态范围|高动态范围播放/采集|—|SoundWire / I²S / TDM接口；低功耗|vivo TWS 5 Pro（搭配BES2720HP）
        |海思 麒麟A1|海思 HiSilicon|华为首代自研音频SoC（2019）|蓝牙5.1 + BLE 5.1双模|自研双耳同步传输架构|SBC / AAC / LDAC / L2HC 2.0|支持主动降噪（耳机端算法）|低功耗；骨声纹；双耳同步|FreeBuds Pro；FreeBuds Studio；FreeBuds 3
        |海思 麒麟A2|海思 HiSilicon|第二代自研音频SoC（2023）|蓝牙5.3 + 星闪（Polar码）|双DSP，算力为A1的2倍|L2HC 3.0/4.0、LDAC、AAC|智慧动态降噪|8Mbps物理带宽；1.5/2.3Mbps无损；PCB缩小20%|FreeBuds Pro 3 / Pro 4；FreeBuds 6
        |海思 麒麟A3|海思 HiSilicon|第三代自研音频芯片（2025）|蓝牙6.0 + 星闪E2.0（2.4/5.8GHz双频）|双DSP + 双DAC，部分版本集成NPU|L2HC 5.0、LDAC、AAC|双擎AI感知降噪（MIMO模型）|16Mbps物理速率；4.6Mbps母带级无损；NPU算力×10|FreeBuds Pro 5；FreeClip 2
        |Apple W1|苹果自研|2016首代无线音频芯片|蓝牙4.2|定制低功耗SoC|AAC / SBC|无|快速配对、稳定连接、超低功耗|AirPods（第一代）
        |Apple H1|苹果自研|2019，AirPods 主力芯片|蓝牙5.0|10个音频核心，90亿次运算/秒|AAC / SBC|主动降噪（Pro/Max机型）|嘿Siri唤醒；游戏低延迟；空间音频与头部追踪|AirPods 2/3；AirPods Pro 1；AirPods Max
        |Apple H2|苹果自研|2022起，算力大幅提升|蓝牙5.3|高算力定制SoC（苹果未公布细节）|AAC / SBC|Pro级ANC，最高为上代2倍|自适应音频/个性化音量/对话感知；助听功能；语音突显|AirPods 4 / AirPods 5；AirPods Pro 2 / Pro 3
        |博通 BCM43014|博通 Broadcom|2019年为三星定制|蓝牙5.0|集成蓝牙+音频DSP+Sensor Hub|SBC / AAC / SSC|算法级降噪（无独立ANC）|InConcert双耳同步；超低功耗|Galaxy Buds（2019）
        |博通 BCM43015|博通 Broadcom|2020年为三星定制|蓝牙5.0|Cortex-M4 + Cortex-M0+ + Xtensa HiFi-3 DSP|SBC / AAC / SSC|支持主动降噪|LPST低功耗影子；eSCO；AFH跳频抗干扰|Galaxy Buds+；Galaxy Buds Live（主控）
        |恒玄 BES3008|恒玄BES|专用降噪协处理芯片|—（配套主控）|独立ANC DSP|—|主动降噪专用|与博通主控协同完成ANC|Galaxy Buds Live（ANC部分）
        |三星 SiP 系统级芯片|三星自研|自研SiP封装（多芯片集成）|未公开|未公开|SSC / AAC / SBC|支持主动降噪|把PMIC等集成进单一封装|Galaxy Buds Pro
        |恒玄 BES2800|恒玄BES|2024，6nm FinFET|双模蓝牙（含LE Audio）+ 低功耗Wi-Fi|多核CPU/GPU/NPU，集成RAM|高清编码（依产品定义）|旗舰级自适应ANC|CPU算力×2、NPU×4（对比BES2700）；端侧AI|Galaxy Buds3 Pro
        |物奇 WQ7036AX|物奇微 WUQI|开放式耳机主控|蓝牙5.x（未公开具体版本）|RISC-V + 高性能DSP双核|AAC / SBC|支持（算法级）|低功耗；多麦ENC；适配耳夹/眼镜形态|华为 FreeClip
        |高通 QCC5181（S5二代）|高通|旗舰，S5 Sound Gen2|5.3/5.4 + LE Audio|双核32位应用处理器 + 双核240MHz Kalimba DSP|aptX Lossless/Adaptive(24bit/96kHz)、aptX Voice、AAC/SBC、LC3|自适应混合ANC|Auracast广播；动态空间音频+头部追踪；20ms低延迟|Bose QC Ultra/Ultra II；Cleer ARC 3；森海塞尔 MTW4（S5二代平台）
        |高通 QCC5121（QCC512x）|高通|2019旗舰|5.1|双核Kalimba DSP|aptX / aptX HD / AAC / SBC|支持ANC|低功耗；TWS+|森海塞尔 MTW2
        |高通 QCC514x系列（QCC5141/5144）|高通|2020旗舰|5.2|32位CPU 80MHz + 双核Kalimba 120MHz|aptX Adaptive / aptX Voice / AAC / SBC|混合ANC|骁龙畅听；低延迟|拜雅 Free BYRD、B&O Beoplay EX/Eleven、森海塞尔 MTW3（平台级确认，具体型号未公开）
        |络达 AB1585|络达/联发科|旗舰|未公开|Cortex-M33F + HiFi5 DSP|依产品定义（LDAC/LC3等）|支持ANC|高算力；LE Audio|JBL Tour Pro 3
        |络达(联发科) MT28xx / AB156x 平台|络达/联发科|索尼等定制SiP|依产品|集成蓝牙+音频DSP|SBC / AAC / LDAC / LC3|配合索尼V/QN芯片|高集成SiP；低功耗双耳同步|索尼 WF-1000XM3/XM4/XM5、LinkBuds S、WH-1000XM4；拜雅 Amiron 300；JBL Live Buds 3；Bose QC Earbuds(2024)
        |联发科/络达 MT2833（SiP GSBR-005）|络达/联发科|2025索尼XM6定制|未公开|集成蓝牙主控|SBC / AAC / LDAC|配合V2+QN3e|单封装集成|索尼 WF-1000XM6
        |索尼 V1/V2 集成处理器|索尼自研|降噪+蓝牙协同|—|V2为32位架构|—|自适应降噪优化器（V2）|与QN系列双芯协同；低功耗|索尼 XM4(V1)/XM5/XM6(V2)、LinkBuds S(V1)
        |索尼 QN1e/QN2e/QN3e HD降噪处理器|索尼自研|独立降噪SoC|—|QN3e运算速度为QN2e的3倍|集成DAC/耳放|双反馈/多麦ANC|32bit音频信号处理|索尼 XM3(QN1e)/XM4/XM5(QN2e)/XM6(QN3e)、WH-1000XM4(QN1)
        |安克 Thus A1（知存科技联合研发）|安克/知存|CIM存算一体AI音频芯片|—|兆级AI降噪模型，约5G FLOPS（较传统提升约150倍）|—|AI兆级降噪|离线语音指令；端侧大模型|soundcore Liberty 5 Pro / Pro Max
        |Greenwaves GAP9|Greenwaves（法）|AI协处理器|—|并行RISC-V簇|—|768kHz采样实时AI降噪|低延迟神经网络推理|Cleer ARC 3 降噪版
        |中科蓝讯 BT8952F（讯龙三代）|中科蓝讯|22nm|5.4 + LE Audio|RISC-V 125MHz + HiFi4 DSP 270MHz|LC3 / SBC / AAC|前馈/混合ANC|内置16Mbit Flash；24bit DAC(SNR101dB)；声加AI通话|FIIL Key Pro
        |物奇 WQ7034AX / WQ7034系列|物奇微 WUQI|中高端|5.3|RISC-V + DSP|LDAC / AAC / SBC|自适应ANC|低功耗；多麦ENC|soundcore Liberty 4 NC；拜雅 AMIRON 100
        |恒玄 BES2700YP|恒玄BES|12nm|5.3|Cortex-M55 + HiFi4 DSP + STAR-MC1 + BECO NPU|LHDC5 / LDAC / AAC / SBC|旗舰ANC|空间音频；端侧AI|华为 FreeBuds Pro 2；三星 Buds2 Pro；漫步者 NeoBuds Pro 2
        |ADI ADAU1777（降噪协处理，非主控）|ADI|4输入2输出Codec+DSP|—|低延迟DSP|—|混合ANC专用|与主控协同完成降噪|1MORE 圈铁主动降噪真无线(2019)；Bose QC II/Ultra 采用ADI降噪IC（型号未公开）
        """.trimMargin()

    internal val models: List<ChipModelEntry> = parseModels(modelRows)

    internal val chips: List<ChipSpec> = parseChips(chipRows)

    /** Matches a Bluetooth device's original name against the catalogue. */
    internal fun match(deviceName: String?): ChipMatch? {
        val raw = deviceName?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val targets =
            buildList {
                add(raw)
                listOf(" LE", "-LE", "_LE").forEach { suffix ->
                    if (raw.endsWith(suffix, ignoreCase = true)) {
                        add(raw.dropLast(suffix.length).trim())
                    }
                }
            }.map(::normalize).filter { it.isNotEmpty() }.distinct()
        if (targets.isEmpty()) return null

        var bestEntry: ChipModelEntry? = null
        var bestScore = 0
        models.forEach { entry ->
            entry.searchTerms.forEach termLoop@{ term ->
                val candidate = normalize(term)
                if (candidate.length < 3) return@termLoop
                targets.forEach { target ->
                    val score =
                        when {
                            candidate == target -> 100_000
                            target.contains(candidate) -> 10_000 + candidate.length
                            candidate.contains(target) && target.length >= 4 -> 5_000 + target.length
                            else -> 0
                        }
                    if (score > bestScore) {
                        bestScore = score
                        bestEntry = entry
                    }
                }
            }
        }
        val entry = bestEntry ?: return null
        return ChipMatch(entry, findChipSpec(entry.chip))
    }

    /** Resolves a chip model string to its platform-level specification. */
    internal fun findChipSpec(chip: String): ChipSpec? {
        val raw = chip.trim()
        if (raw.isEmpty() || raw == "—" || raw == "未公开" || raw == "芯片未公开") return null
        val target = normalize(raw)
        if (target.isEmpty()) return null
        val familyHint = chipFamilyHints.entries.firstOrNull { target.contains(it.key) }?.value
        if (familyHint != null) {
            val hinted = chips.firstOrNull { normalize(it.name).contains(normalize(familyHint)) }
            if (hinted != null) return hinted
        }
        var bestSpec: ChipSpec? = null
        var bestScore = 0
        chips.forEach { spec ->
            val score = chipScore(raw, target, spec)
            if (score > bestScore) {
                bestScore = score
                bestSpec = spec
            }
        }
        return bestSpec?.takeIf { bestScore >= 6 }
    }

    private fun chipScore(rawChip: String, target: String, spec: ChipSpec): Int {
        val name = spec.name
        val normalizedName = normalize(name)
        var score = 0
        if (normalizedName == target) score = 100_000
        if (normalizedName.length >= 5 && (target.contains(normalizedName) || normalizedName.contains(target))) {
            score = maxOf(score, 10_000 + minOf(normalizedName.length, target.length))
        }

        val variants =
            buildList {
                add(name.substringAfter(' ').trim())
                add(name.substringBefore('（').substringBefore('(').trim())
                add(name.substringAfter(' ').substringBefore('（').substringBefore('(').trim())
            }
        variants.forEach { variant ->
            val normalizedVariant = normalize(variant)
            if (normalizedVariant.length >= 4 &&
                (target.contains(normalizedVariant) || normalizedVariant.contains(target))
            ) {
                score = maxOf(score, 8_000 + minOf(normalizedVariant.length, target.length))
            }
        }

        val targetTokens = tokenize(rawChip)
        val nameTokens = tokenize(name)
        var tokenScore = 0
        targetTokens.forEach { targetToken ->
            nameTokens.forEach { nameToken ->
                if (targetToken.length >= 3 && nameToken.length >= 3) {
                    val sharedPrefix = commonPrefixLength(targetToken, nameToken)
                    tokenScore +=
                        when {
                            targetToken == nameToken -> targetToken.length * 3
                            targetToken.contains(nameToken) || nameToken.contains(targetToken) ->
                                minOf(targetToken.length, nameToken.length) * 2

                            sharedPrefix >= 7 -> sharedPrefix * 2
                            else -> 0
                        }
                }
            }
        }
        return maxOf(score, tokenScore)
    }

    private val ChipModelEntry.searchTerms: List<String>
        get() =
            buildList {
                add(model)
                add("$brand $model")
                brand.split('/', '、').forEach { part -> add("$part $model") }
                addAll(extraAliases[model].orEmpty())
            }

    private fun parseModels(block: String): List<ChipModelEntry> =
        block
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val parts = line.split('|')
                fun part(index: Int): String = parts.getOrElse(index) { "" }.trim()
                ChipModelEntry(
                    brand = part(0),
                    model = part(1),
                    chip = part(2),
                    chipVendor = part(3),
                    bluetoothVersion = part(4),
                    codecs = part(5),
                    features = part(6),
                    credibility = part(7),
                    source = part(8).takeIf { it.isNotEmpty() },
                )
            }.toList()

    private fun parseChips(block: String): List<ChipSpec> =
        block
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val parts = line.split('|')
                fun part(index: Int): String = parts.getOrElse(index) { "" }.trim()
                ChipSpec(
                    name = part(0),
                    vendor = part(1),
                    positioning = part(2),
                    bluetoothVersion = part(3),
                    cpu = part(4),
                    codecs = part(5),
                    anc = part(6),
                    features = part(7),
                    representatives = part(8),
                )
            }.toList()

    private fun normalize(raw: String): String {
        var text = raw.lowercase()
        brandAliases.forEach { (from, to) -> text = text.replace(from, to) }
        val builder = StringBuilder(text.length)
        text.forEach { character ->
            when {
                character.isLetterOrDigit() -> builder.append(character)
                character == '+' -> builder.append(character)
            }
        }
        return builder.toString()
    }

    private fun tokenize(raw: String): List<String> =
        raw
            .lowercase()
            .split(Regex("[^a-z0-9\\u4e00-\\u9fff]+"))
            .filter { it.isNotBlank() }

    private fun commonPrefixLength(first: String, second: String): Int {
        val limit = minOf(first.length, second.length)
        var index = 0
        while (index < limit && first[index] == second[index]) {
            index++
        }
        return index
    }
}
