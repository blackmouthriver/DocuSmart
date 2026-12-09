package com.docsmart.features.summarizer.domain

/** Palabras vacias (articulos, preposiciones...) de los idiomas de la app: no cuentan para puntuar una oracion. */
internal object SummaryStopwords {
    private val WHITESPACE = Regex("\\s+")

    private val RAW: Map<String, String> =
        mapOf(
            "es" to
                """
            de la que el en y a los del se las por un para con no una su al lo como más pero sus le ya o este sí
            porque esta entre cuando muy sin sobre también me hasta hay donde quien desde todo nos durante todos
            uno les ni contra otros ese eso ante ellos e esto mí antes algunos qué unos yo otro otras otra él
            tanto esa estos mucho quienes nada muchos cual poco ella estar estas algunas algo nosotros es son
            fue ser ha han había era está están puede pueden cada tiene tienen
            """,
            "en" to
                """
            the and for with that this these those from have has had will would can could should does did his
            her their our your which whom what when where why how all each other some such nor only own same
            than too very just was were been being not are its into about also there then them they you she him
            who any more most
            """,
            "pt" to
                """
            o a os as e do da em de que não uma para com por mais como mas foi ele das tem seu sua ser quando
            muito nos já está eu também pelo pela até isso ela entre era depois sem mesmo aos ter seus quem nas
            esse eles estão você tinha foram essa num nem suas meu minha numa pelos elas havia seja qual será
            nós tenho lhe deles essas esses pelas este fosse dele são pode podem cada
            """,
            "fr" to
                """
            le la de et du au en un les des est une que dans qui pour pas par sur plus avec son ses aux ont été
            être cette mais comme sont nous vous leur leurs elle elles ils ont aussi tout tous fait peut sans
            entre très même dont alors ces cet ainsi encore donc après avant chez sous lui avait était
            """,
            "it" to
                """
            il lo la di e che per non una sono della delle dei degli del con come anche più dalla dalle nella
            nelle nel questo questa quello quella essere stato stata hanno aveva erano può sua suo suoi sue loro
            tra fra molto tutto tutti dopo prima senza ogni quando dove anche alla alle agli
            """,
            "de" to
                """
            der die das und ist den dem des ein eine einer eines einem einen nicht mit sich auf für von zu im in
            an auch als aus bei nach wie wird werden wurde wurden sind war hat haben oder aber noch nur schon
            über um vor sie er es wir ihr ihre ihren seine seiner kann können dass diese dieser dieses durch zum
            zur
            """,
            "ca" to
                """
            el la els les de i que per una els les del amb com més són està han pel als seu seva seus seves però
            també quan molt tot tots ser era fou entre sense sobre fins això aquest aquesta aquests aquestes
            ells elles cada pot poden després abans perquè
            """,
            "eu" to
                """
            eta bat edo baina ere izan da dira zen ziren du dute zuen hau hori hura honek horrek dela dute egin
            oso beste bere haien gure zure ditu bezala gabe arte baino nahiz ezin daiteke behar
            """,
            "ru" to
                """
            и в во не что он на я с со как а то все она так его но да ты к у же вы за бы по только ее мне было
            вот от меня еще нет о из ему теперь когда даже ну вдруг ли если уже или ни быть был него до вас
            нибудь опять уж вам ведь там потом себя ничего ей может они тут где есть надо ней для мы тебя их чем
            была сам чтоб без будто чего раз тоже себе под будет ж тогда кто этот того потому этого какой совсем
            ним здесь этом один почти мой тем чтобы нее были куда зачем всех никогда можно при наконец два об
            другой хоть после над больше тот через эти нас про всего них какая много разве три эту моя впрочем
            хорошо свою этой перед иногда лучше чуть том нельзя такой им более всегда конечно всю между это
            также
            """,
            "ko" to
                """
            그리고 그러나 하지만 그래서 또는 및 등 이 그 저 것 수 있다 있는 없는 하는 하고 한다 했다 에서 으로 에게 의 를 을 는 은 가 이다 입니다 합니다 됩니다 그것 이것 저것
            때문에 위해 대한 통해
            """,
        )

    private val SETS: Map<String, Set<String>> =
        RAW.mapValues { (_, text) -> text.trimIndent().split(WHITESPACE).filter { it.isNotEmpty() }.toSet() }

    val LANGUAGES: Set<String> = SETS.keys

    fun forLanguage(language: String): Set<String> = SETS[language] ?: emptySet()
}
