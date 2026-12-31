package com.samisalah.zawiya.core

/**
 * Which picture goes with something of theirs, worked out from its name in any of the six languages. The ids are the names of the
 * app’s own pictures. A picture the person picked always wins.
 */
object TaskPic {
    /** Pen and paper, for anything the words don’t give away. */
    const val PLAIN = "work"

    // the first that matches wins, so the narrow kinds come before the wide ones
    private val words: List<Pair<String, String>> = listOf(
        "quran" to "quran qur'an koran surah juz hifz tilawah tajweed tajwid murajaah mushaf kuran sure hafızlık corán azora قرآن القرآن سورة جزء حفظ تلاوة تجويد مراجعة المصحف سوره حفظ پارہ تلاوت",
        "masjid" to "masjid mosque jumuah jumma jummah khutbah halaqa halaqah cami camii mescit mezquita مسجد المسجد الجامع جامع خطبة الجمعة حلقة خطبه",
        "sleep" to "sleep nap bed bedtime uyku uyu uyumak yat dormir siesta sueño نوم النوم قيلولة انام سونا نيند خواب خوابیدن",
        "gym" to "gym workout exercise run running swim swimming football soccer basketball walk training sport sports spor antrenman koşu yürüyüş gimnasio ejercicio correr nadar fútbol caminar رياضة الرياضة تمرين تمارين نادي جري مشي سباحة ورزش جم دوڑ باشگاه دویدن پیاده",
        "travel" to "flight airport travel trip plane train bus drive passport hotel pack packing uçuş havalimanı seyahat yolculuk otobüs vuelo aeropuerto viaje avión tren سفر السفر مطار المطار رحلة طائرة قطار جواز پرواز ہوائی ایئرپورٹ سفر فرودگاه بلیط",
        "clean" to "clean cleaning laundry dishes vacuum sweep mop tidy trash garbage organize temizlik temizle çamaşır bulaşık süpür limpiar limpieza lavar ropa platos basura تنظيف نظف غسيل الغسيل اغسل رتب ترتيب كنس القمامة صفائی کپڑے دھونا برتن نظافت تمیز شستن ظرف لباسشویی",
        "meal" to "breakfast lunch dinner supper meal cook cooking eat iftar suhoor sahur coffee kahvaltı öğle akşam yemek yemeği pişir desayuno almuerzo comida cena cocinar comer فطور الفطور غداء الغداء عشاء العشاء سحور إفطار افطار طبخ اطبخ أكل ناشتہ کھانا پکانا سحری افطاری صبحانه ناهار شام آشپزی غذا",
        "call" to "call phone ring text message email reply ara araması telefon mesaj yanıtla llamar llamada teléfono mensaje correo responder اتصل اتصال مكالمة هاتف كلم رسالة راسل رد ایمیل کال فون پیغام جواب زنگ تماس تلفن پیام پاسخ",
        "study" to "study class lecture lab exam test quiz homework assignment read reading essay thesis course chapter school college university revise report project ders sınav ödev çalış okul üniversite oku kitap estudiar clase examen tarea leer curso escuela universidad دراسة ادرس درس محاضرة امتحان اختبار واجب اقرأ قراءة بحث مشروع تقرير مدرسة جامعة مذاكرة پڑھائی پڑھنا امتحان کلاس سبق مطالعه آزمون تکلیف کلاس دانشگاه",
        "errand" to "buy shop shopping grocery groceries store market return pick pickup drop mail post bank pharmacy pay bill dmv al satın alışveriş market öde fatura banka eczane comprar compras tienda mercado pagar factura banco farmacia devolver recoger شراء اشتر اشتري تسوق السوق مقاضي بقالة ادفع فاتورة البنك صيدلية رجع استلم خریدنا خریداری بازار بل بینک دکان خرید فروشگاه پرداخت قبض بانک داروخانه",
        "family" to "family mom mum dad mother father parents brother sister wife husband kids children son daughter grandma grandpa uncle aunt friend friends visit guest guests aile anne annem baba kardeş eş çocuk çocuklar arkadaş ziyaret familia mamá papá padres hermano hermana esposa esposo hijos hijo hija abuela abuelo amigo amigos visitar عائلة العائلة أمي امي أبي ابي والدي والدتي أهلي اهلي أخي اخي أختي اختي زوجتي زوجي الأولاد اولاد ابني ابنتي جدتي جدي صديقي أصدقاء زيارة ضيوف امی ابو والدین بھائی بہن بیوی بچے دوست ملاقات مامان بابا خانواده برادر خواهر همسر بچه دوستان دیدن",
    )

    private val kinds: List<Pair<String, Set<String>>> by lazy {
        words.map { (id, all) -> id to all.split(' ').map { Find.plain(it).trim() }.filter { it.isNotEmpty() }.toSet() }
    }

    /** The picture the words ask for, or null when none of them say. */
    fun guess(title: String): String? {
        val said = Find.plain(title).split(' ').filter { it.isNotEmpty() }.flatMap { w ->
            // Arabic writes "the" and "and" onto the word, and English and Spanish add an s
            listOfNotNull(w, w.takeIf { it.length > 3 && it.startsWith("ال") }?.drop(2), w.takeIf { it.length > 3 && it.startsWith("وال") }?.drop(3),
                w.takeIf { it.length > 3 && it.endsWith("s") }?.dropLast(1))
        }.toSet()
        return kinds.firstOrNull { (_, set) -> said.any { it in set } }?.first
    }

    /** The picture for a task: their own pick, else what the words say, else pen and paper. */
    fun of(title: String, picked: String? = null): String = picked?.takeIf { it.isNotBlank() } ?: guess(title) ?: PLAIN
}
