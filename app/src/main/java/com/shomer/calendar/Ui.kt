package com.shomer.calendar

/**
 * UI words in "Everything" Hebrew mode (Settings → Hebrew text → Everything). In Less/More the
 * English text is kept. Unknown strings pass through unchanged, so callers can wrap anything.
 */
object Ui {
    private val HE = mapOf(
        // soft keys
        "Menu" to "תפריט", "Open" to "פתח", "Add" to "הוסף", "Back" to "צוריק", "Close" to "מאך צו", "Save" to "שמור",
        "Change" to "שנה", "Edit" to "ערוך", "Select" to "בחר", "Go" to "גיי", "Delete" to "מחק",
        // screens and menu
        "Settings" to "הגדרות", "New event" to "נייע געשעעניש", "Events" to "געשעענישן",
        "Today" to "היינט", "Go to date" to "גיי צו א דאטום", "Add event" to "הוסף געשעעניש", "About" to "וועגן",
        "Delete?" to "מחק?", "Where" to "וואו",
        "No events. Choose Menu → Add event." to "קיין געשעענישן. קלייב תפריט ← הוסף געשעעניש.",
        "No events." to "קיין געשעענישן.", "Some events could not be loaded." to "מ׳האט נישט געקענט לאדן טייל געשעענישן.", "Press Menu, then Add event." to "דריק תפריט, דערנאך הוסף געשעעניש.",
        "Saved" to "נשמר",
        "Saved on this phone only. No reminders." to "נשמר נאר אין טעלעפאן. אן דערמאנונגען.",
        "Saved, but the phone calendar could not set the reminder." to "נשמר, אבער אן דערמאנונג אינעם טעלעפאן לוח.",
        // form
        "Title" to "נאמען", "Date" to "דאטום", "Time" to "צייט", "Repeat" to "איבערחזר'ן", "Reminder" to "דערמאנונג",
        "All day" to "גאנצן טאג", "Never" to "קיינמאל", "Every day" to "יעדן טאג", "Every week" to "יעדע וואך",
        "Every month" to "יעדן חודש", "Every year" to "יעדעס יאר", "None" to "קיינע", "Type a title" to "שרייב א נאמען",
        // settings
        "Hebrew text" to "עברית", "In Israel" to "ארץ ישראל", "Show parsha" to "ווייז פרשה",
        "Date changes at night" to "דאטום טוישט זיך ביי נאכט", "Date at nightfall" to "דאטום ביי נאכט",
        "Nightfall place" to "ארט פאר צאת הכוכבים", "Use zmanim place" to "נוץ דעם ארט פון זמנים",
        "Uses the last saved place" to "דער לעצטער געשפארטער ארט", "Fixed place" to "באשטימטער ארט",
        "Brooklyn" to "ברוקלין", "Jerusalem" to "ירושלים", "Theme" to "פארבן", "Direction" to "ריכטונג",
        "Display" to "אויסזען", "Calendar" to "לוח", "Other" to "אנדערע",
        "Save events to" to "שפייכלער", "Automatic" to "אויטאמאטיש", "This phone only" to "נאר אין טעלעפאן",
        "Use phone calendar" to "נוץ דעם טעלעפאן לוח", "No permission needed" to "קיין רשות נישט נויטיג",
        "Requires calendar access" to "דארף רשות פארן לוח",
        "ON" to "יא", "OFF" to "ניין", "Dark" to "טונקל", "Light" to "ליכטיג",
        "Shabbos names + date" to "שבת + דאטום", "+ holiday names" to "+ יום טוב", "all text" to "אלע טעקסט",
        "Less" to "ווייניגער", "More" to "מער", "Everything" to "אלעס",
        "Right-to-left" to "רעכטס צו לינקס", "Left-to-right" to "לינקס צו רעכטס",
        "Follow system" to "ווי דער טעלעפאן", "Shomer Light" to "שומר ליכטיג", "Shomer Dark" to "שומר טונקל",
        // 0.2.4
        "Hebrew months" to "אידישע חדשים", "Off: Gregorian months" to "אויס: ענגלישע חדשים",
        "Gregorian months" to "ענגלישע חדשים",
        "Help" to "הילף", "Days" to "טעג", "OK to choose" to "OK צו קלייבן", "Type" to "שרייב",
        // zmanim
        "Zmanim" to "זמנים", "Zmanim settings" to "זמנים הגדרות", "Show on day screen" to "ווייז אויפן טאג",
        "Place" to "ארט", "Elevation" to "הייך", "Candle lighting" to "הדלקת נרות", "Havdalah" to "הבדלה",
        "min before sunset" to "מינוט פאר שקיעה", "min after sunset" to "מינוט נאך שקיעה", "Nightfall 8.5°" to "צאת הכוכבים 8.5°",
        "Zman names" to "נעמען פון זמנים", "Follow language" to "ווי די שפראך", "English" to "ענגליש",
        "Show place details" to "ווייז ארט פרטים", "Display mode" to "ווי צו ווייזן", "Simple list" to "איין ליסטע",
        "By time of day" to "לויט טאג-צייט", "Show seconds" to "ווייז סעקונדעס", "24-hour clock" to "24-שעה זייגער",
        "Times shown" to "וועלכע זמנים", "Show all" to "ווייז אלע", "Main ones only" to "נאר די הויפט", "Only on its day" to "נאר אויף זיין טאג",
        "City list" to "שטעט", "Type coordinates" to "שרייב קאארדינאטן", "Latitude" to "ברייט (Latitude)", "Longitude" to "לענג (Longitude)",
        "West is minus" to "מערב איז מינוס", "Time zone" to "צייט זאנע", "Phone" to "טעלעפאן", "Location" to "קאארדינאטן",
        "Meters above sea level. 0 = none." to "מעטער איבער ים. 0 = קיינע.",
        "No times. Sun does not rise or set here today, or all are hidden." to "קיין זמנים. די זון גייט נישט אויף אדער אונטער, אדער אלע זענען באהאלטן.",
        "Latitude: -90 to 90" to "ברייט: 90- ביז 90", "Longitude: -180 to 180" to "לענג: 180- ביז 180", "Type meters, 0 to 9000" to "שרייב מעטער, 0 ביז 9000",
        "Location is off. Turn it on, or choose a city." to "ארט איז אויסגעלאשן. צינד עס אן, אדער קלייב א שטאט.",
        "Finding your location… (up to 2 minutes, best outdoors)" to "זוכט אייער ארט… (ביז 2 מינוט, בעסער אינדרויסן)",
        "GPS did not work. Choose a city or type coordinates." to "GPS האט נישט געארבעט. קלייב א שטאט אדער שרייב קאארדינאטן.",
        "No GPS fix. Choose a city or type coordinates." to "קיין GPS. קלייב א שטאט אדער שרייב קאארדינאטן.",
        "No location permission. Choose a city or type coordinates." to "קיין רשות פאר ארט. קלייב א שטאט אדער שרייב קאארדינאטן.",
    )

    fun tr(level: Int, s: String): String = if (level >= 2) HE[s] ?: s else s
}
