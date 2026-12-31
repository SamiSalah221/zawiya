import com.samisalah.zawiya.core.TaskPic

/** Which picture a name gets, in each of the six languages. */
fun taskPicRules() {
    val says = mapOf(
        "Call the bank" to "call", "Reply about the booth" to "call", "اتصل بأمي" to "call", "Annemi ara" to "call", "Llamar al médico" to "call", "امی کو فون کریں" to "call", "تماس با دایی" to "call",
        "Lab report" to "study", "Read chapter 4" to "study", "مذاكرة الرياضيات" to "study", "Sınava çalış" to "study", "Estudiar para el examen" to "study", "امتحان کی پڑھائی" to "study", "تکلیف دانشگاه" to "study",
        "Buy milk" to "errand", "اشتري الخبز" to "errand", "Ekmek al market" to "errand", "Comprar pan" to "errand",
        "Lunch" to "meal", "تحضير العشاء" to "meal", "Akşam yemeği" to "meal", "ناهار" to "meal",
        "Visit grandma" to "family", "زيارة العائلة" to "family", "Kardeşimle ziyaret" to "family", "Gym" to "gym", "تمرين" to "gym", "Spor" to "gym",
        "Book the flight" to "travel", "حجز الطيران والسفر" to "travel", "Maleta para el viaje" to "travel",
        "Do the laundry" to "clean", "تنظيف المطبخ" to "clean", "Bulaşık" to "clean", "Limpiar el baño" to "clean",
        "Quran, two pages" to "quran", "مراجعة القرآن" to "quran", "Cuma camii" to "masjid", "صلاة في المسجد" to "masjid",
        "Sleep early" to "sleep", "Erken uyu" to "sleep", "نوم مبكر" to "sleep")
    for ((name, id) in says) eq(TaskPic.of(name), id, "“$name”")
    eq(TaskPic.of("Sort the thing"), TaskPic.PLAIN, "nothing says, so pen and paper")
    eq(TaskPic.of(""), TaskPic.PLAIN, "no name at all")
    eq(TaskPic.of("Recall the callus"), TaskPic.PLAIN, "whole words only")
    eq(TaskPic.of("Call the bank", "gym"), "gym", "their own pick wins")
    eq(TaskPic.of("Call the bank", ""), "call", "an empty pick is none")
    // the app’s own are picked by id, and none of them is left without one
    for (i in com.samisalah.zawiya.core.Library.all) eq(TaskPic.builtIn(i.id) != null, true, "a picture for ${i.id}")
    for (r in listOf("Up for suhoor", "Suhoor", "Make wudu", "Get up and make wudu", "Eid prayer", "Breakfast", "Lunch", "Dinner", "Iftar and dinner", "Midday rest", "Taraweeh", "Wind down", "Sleep")) eq(TaskPic.builtIn(r) != null, true, "a picture for $r")
    for (s in listOf("s-fajr2", "s-sit", "s-ghusl", "s-dhuhr", "s-maghrib2", "s-isha2", "s-jumuah", "duha", "qaylulah", "fast", "witr", "night", "taraweeh", "home2")) eq(TaskPic.builtIn(s) != null, true, "a picture for $s")
    eq(TaskPic.builtIn("Get up and make wudu"), "drop", "water, for wudu")
}
