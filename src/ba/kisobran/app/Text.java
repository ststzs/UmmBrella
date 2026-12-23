package ba.kisobran.app;

import java.util.Locale;

/** Svi tekstovi aplikacije. Redoslijed u svakom jeziku mora pratiti K; to provjerava TextTest. */
final class Text {
    enum K {
        YES, MAYBE, NO, TAKE, TAKE_SNOW, TAKE_MAYBE, NOT_NEEDED,
        RAIN, SNOW, CHANCE, AMOUNT, TEMP, RANGE, WIND,
        CHECKING, WHERE, NO_LOCATION, UNKNOWN, NO_INTERNET, SERVICE_DOWN, SOURCE,
        YOUR_LOCATION, MY_LOCATION, REFRESH,
        ADD_PLACE, EXAMPLE, REMOVE_HINT, SEARCH, CANCEL, SEARCHING, NOT_FOUND, NOT_FOUND_LONG,
        PICK_TO_SEE, PICK_CITY, REMOVE_Q, REMOVE,
        NOTIFICATION, BELL_AT, BELL_OFF, BELL_ALLOW, NO_PLACES, CHANGE_TIME, SUDDEN, TRY_NOW,
        TURN_OFF, CHOOSE_PLACES, BACKGROUND, NOTIFY_FOR, DONE,
        OPEN_APP, CHOOSE_IN_MENU, FAILED, WEATHER_CHANGED, LANGUAGE,
        THEME, SKY, SUNSET, NATURE, MIDNIGHT,
        ICONS, COLORS, CHARACTERS, FLAT, LINES
    }

    static final String DEFAULT = "en";
    static final String[] CODES = {"en", "sr", "ro", "zh", "hi", "es", "ar", "fr", "pt", "ru", "de"};
    static final String[] NAMES = {"English", "Srpski", "Română", "中文", "हिन्दी", "Español",
            "العربية", "Français", "Português", "Русский", "Deutsch"};

    static final String[][] ALL = {
        { // en
            "YES", "MAYBE", "NO", "Take an umbrella", "It will snow, take an umbrella",
            "Take one just in case", "You don't need an umbrella today",
            "Rain around %s", "Snow around %s", "Chance of precipitation: %d%%", "Amount: %s mm",
            "Temperature: %s °C", "%d to %d", "Strong wind, a raincoat is better",
            "Checking the forecast", "Where are you?", "I can't find your location. Add a city with + above",
            "I don't know", "Check your internet and try again",
            "The forecast service is down, try again later", "Source: %s",
            "Your location", "My location", "Refresh",
            "Add a place", "e.g. London", "To remove a place, press and hold its tab.", "Search", "Cancel",
            "Searching: %s", "Not found", "I can't find that city",
            "Choose a city to see the forecast", "Choose a city", "Remove %s?", "Remove",
            "Notification", "Notification at %s", "Notification off", "Allow notifications",
            "No places selected", "Change time", "Sudden changes during the day: %s", "Try it now",
            "Turn off all", "Choose places", "Allow background activity", "Notify me for", "Done",
            "Open the app so I can find your location", "Choose them in the notification menu",
            "I couldn't check the forecast for all places", "%s: weather change", "Language",
            "Theme", "Sky", "Sunset", "Nature", "Midnight",
            "Icons", "Colors", "Characters", "Colorful", "Lines"
        },
        { // sr
            "DA", "MOŽDA", "NE", "Ponesi kišobran", "Pada snijeg, ponesi kišobran",
            "Ponesi ga za svaki slučaj", "Danas ti ne treba kišobran",
            "Kiša oko %s", "Snijeg oko %s", "Vjerovatnoća padavina: %d %%", "Količina: %s mm",
            "Temperatura: %s °C", "%d do %d", "Jak vjetar, bolja je kabanica",
            "Provjeravam prognozu", "Gdje si?", "Ne mogu da nađem lokaciju. Dodaj grad na + gore",
            "Ne znam", "Provjeri internet pa pokušaj ponovo",
            "Servis za prognozu trenutno ne radi, pokušaj kasnije", "Izvor: %s",
            "Tvoja lokacija", "Moja lokacija", "Osvježi",
            "Dodaj mjesto", "npr. Banja Luka", "Mjesto uklanjaš dugim pritiskom na njegov tab.", "Traži", "Odustani",
            "Tražim: %s", "Nema ga", "Ne mogu da nađem taj grad",
            "Izaberi grad da vidim prognozu", "Izaberi grad", "Ukloniti %s?", "Ukloni",
            "Obavještenje", "Obavještenje u %s", "Obavještenje isključeno", "Dozvoli obavještenja",
            "Nema izabranih mjesta", "Promijeni vrijeme", "Nagle promjene preko dana: %s", "Isprobaj odmah",
            "Isključi sve", "Izaberi mjesta", "Dozvoli rad u pozadini", "Obavještenja za", "Gotovo",
            "Otvori aplikaciju da odredim mjesto", "Izaberi ih u meniju za obavještenja",
            "Nisam uspio provjeriti prognozu za sva mjesta", "%s: promjena vremena", "Jezik",
            "Tema", "Nebo", "Zalazak", "Priroda", "Ponoć",
            "Ikonice", "Boje", "Likovi", "U boji", "Linije"
        },
        { // ro
            "DA", "POATE", "NU", "Ia umbrela", "Va ninge, ia umbrela",
            "Ia-o pentru orice eventualitate", "Azi nu ai nevoie de umbrelă",
            "Ploaie în jur de %s", "Ninsoare în jur de %s", "Probabilitate de precipitații: %d%%", "Cantitate: %s mm",
            "Temperatura: %s °C", "%d până la %d", "Vânt puternic, mai bine o pelerină de ploaie",
            "Verific prognoza", "Unde ești?", "Nu îți găsesc locația. Adaugă un oraș cu + de sus",
            "Nu știu", "Verifică internetul și încearcă din nou",
            "Serviciul de prognoză nu funcționează acum, încearcă mai târziu", "Sursa: %s",
            "Locația ta", "Locația mea", "Actualizează",
            "Adaugă un loc", "de ex. București", "Ca să ștergi un loc, ține apăsat pe fila lui.", "Caută", "Anulează",
            "Caut: %s", "Negăsit", "Nu găsesc acest oraș",
            "Alege un oraș ca să vezi prognoza", "Alege un oraș", "Ștergi %s?", "Șterge",
            "Notificare", "Notificare la %s", "Notificare dezactivată", "Permite notificările",
            "Niciun loc selectat", "Schimbă ora", "Schimbări bruște în timpul zilei: %s", "Încearcă acum",
            "Dezactivează tot", "Alege locurile", "Permite activitatea în fundal", "Notificări pentru", "Gata",
            "Deschide aplicația ca să îți găsesc locația", "Alege-le din meniul de notificări",
            "Nu am putut verifica prognoza pentru toate locurile", "%s: schimbare de vreme", "Limbă",
            "Temă", "Cer", "Apus", "Natură", "Miezul nopții",
            "Pictograme", "Culori", "Personaje", "Colorate", "Linii"
        },
        { // zh
            "要", "可能", "不用", "带上雨伞", "会下雪，带上雨伞",
            "带一把以防万一", "今天不需要带伞",
            "%s 左右有雨", "%s 左右有雪", "降水概率：%d%%", "降水量：%s 毫米",
            "气温：%s °C", "%d 至 %d", "风很大，穿雨衣更好",
            "正在查看天气预报", "你在哪里？", "找不到你的位置。请点上方的 + 添加城市",
            "不知道", "请检查网络后重试",
            "天气预报服务暂时不可用，请稍后再试", "来源：%s",
            "你的位置", "我的位置", "刷新",
            "添加地点", "例如：北京", "长按标签即可删除地点。", "搜索", "取消",
            "正在搜索：%s", "未找到", "找不到这个城市",
            "选择城市以查看天气预报", "选择城市", "删除 %s？", "删除",
            "通知", "%s 通知", "通知已关闭", "允许通知",
            "未选择地点", "更改时间", "白天天气突变提醒：%s", "立即试用",
            "全部关闭", "选择地点", "允许后台运行", "接收以下地点的通知", "完成",
            "打开应用以确定你的位置", "请在通知菜单中选择",
            "未能查看所有地点的天气预报", "%s：天气有变", "语言",
            "主题", "天空", "日落", "自然", "午夜",
            "图标", "颜色", "卡通", "彩色", "线条"
        },
        { // hi
            "हाँ", "शायद", "नहीं", "छाता ले जाएँ", "बर्फ़ गिरेगी, छाता ले जाएँ",
            "एहतियात के लिए छाता ले जाएँ", "आज छाते की ज़रूरत नहीं है",
            "बारिश लगभग %s", "बर्फ़बारी लगभग %s", "वर्षा की संभावना: %d%%", "मात्रा: %s मिमी",
            "तापमान: %s °C", "%d से %d", "तेज़ हवा है, रेनकोट बेहतर रहेगा",
            "पूर्वानुमान देखा जा रहा है", "आप कहाँ हैं?", "आपका स्थान नहीं मिला। ऊपर + से शहर जोड़ें",
            "पता नहीं", "इंटरनेट जाँचें और फिर कोशिश करें",
            "पूर्वानुमान सेवा अभी बंद है, बाद में कोशिश करें", "स्रोत: %s",
            "आपका स्थान", "मेरा स्थान", "रीफ़्रेश करें",
            "स्थान जोड़ें", "जैसे: दिल्ली", "स्थान हटाने के लिए उसके टैब को दबाकर रखें।", "खोजें", "रद्द करें",
            "खोज जारी: %s", "नहीं मिला", "यह शहर नहीं मिला",
            "पूर्वानुमान देखने के लिए शहर चुनें", "शहर चुनें", "%s को हटाएँ?", "हटाएँ",
            "सूचना", "सूचना का समय: %s", "सूचना बंद है", "सूचनाओं की अनुमति दें",
            "कोई स्थान नहीं चुना गया", "समय बदलें", "दिन में अचानक बदलाव: %s", "अभी आज़माएँ",
            "सब बंद करें", "स्थान चुनें", "बैकग्राउंड में चलने की अनुमति दें", "इन स्थानों की सूचना", "हो गया",
            "स्थान पता करने के लिए ऐप खोलें", "इन्हें सूचना मेनू में चुनें",
            "सभी स्थानों का पूर्वानुमान नहीं देखा जा सका", "%s: मौसम में बदलाव", "भाषा",
            "थीम", "आसमान", "सूर्यास्त", "प्रकृति", "आधी रात",
            "आइकन", "रंग", "किरदार", "रंगीन", "रेखाएँ"
        },
        { // es
            "SÍ", "QUIZÁS", "NO", "Lleva paraguas", "Va a nevar, lleva paraguas",
            "Llévalo por si acaso", "Hoy no necesitas paraguas",
            "Lluvia sobre %s", "Nieve sobre %s", "Probabilidad de precipitación: %d %%", "Cantidad: %s mm",
            "Temperatura: %s °C", "%d a %d", "Viento fuerte, mejor un impermeable",
            "Consultando el pronóstico", "¿Dónde estás?", "No encuentro tu ubicación. Añade una ciudad con + arriba",
            "No lo sé", "Revisa tu conexión a internet e inténtalo de nuevo",
            "El servicio de pronóstico no funciona ahora, inténtalo más tarde", "Fuente: %s",
            "Tu ubicación", "Mi ubicación", "Actualizar",
            "Añadir un lugar", "p. ej. Madrid", "Para quitar un lugar, mantén pulsada su pestaña.", "Buscar", "Cancelar",
            "Buscando: %s", "No aparece", "No encuentro esa ciudad",
            "Elige una ciudad para ver el pronóstico", "Elige una ciudad", "¿Quitar %s?", "Quitar",
            "Notificación", "Notificación a las %s", "Notificación desactivada", "Permitir notificaciones",
            "Ningún lugar elegido", "Cambiar la hora", "Cambios bruscos durante el día: %s", "Probar ahora",
            "Desactivar todo", "Elegir lugares", "Permitir actividad en segundo plano", "Notificaciones para", "Listo",
            "Abre la aplicación para encontrar tu ubicación", "Elígelos en el menú de notificaciones",
            "No pude consultar el pronóstico de todos los lugares", "%s: cambio de tiempo", "Idioma",
            "Tema", "Cielo", "Atardecer", "Naturaleza", "Medianoche",
            "Iconos", "Colores", "Personajes", "A color", "Líneas"
        },
        { // ar
            "نعم", "ربما", "لا", "خذ مظلة", "ستتساقط الثلوج، خذ مظلة",
            "خذها احتياطًا", "لا تحتاج إلى مظلة اليوم",
            "مطر حوالي %s", "ثلج حوالي %s", "احتمال هطول الأمطار: %d%%", "الكمية: %s مم",
            "درجة الحرارة: %s °C", "%d إلى %d", "رياح قوية، معطف المطر أفضل",
            "جارٍ التحقق من التوقعات", "أين أنت؟", "لا أستطيع تحديد موقعك. أضف مدينة بالضغط على + في الأعلى",
            "لا أعرف", "تحقق من الإنترنت وحاول مرة أخرى",
            "خدمة التوقعات لا تعمل حاليًا، حاول لاحقًا", "المصدر: %s",
            "موقعك", "موقعي", "تحديث",
            "إضافة مكان", "مثلًا: القاهرة", "لإزالة مكان، اضغط مطولًا على تبويبه.", "بحث", "إلغاء",
            "جارٍ البحث: %s", "غير موجود", "لا أستطيع العثور على هذه المدينة",
            "اختر مدينة لعرض التوقعات", "اختر مدينة", "إزالة %s؟", "إزالة",
            "الإشعار", "إشعار الساعة %s", "الإشعار متوقف", "السماح بالإشعارات",
            "لم يتم اختيار أي مكان", "تغيير الوقت", "التغيرات المفاجئة خلال اليوم: %s", "جرّب الآن",
            "إيقاف الكل", "اختيار الأماكن", "السماح بالعمل في الخلفية", "إشعارات لـ", "تم",
            "افتح التطبيق لتحديد موقعك", "اخترها من قائمة الإشعارات",
            "تعذر التحقق من التوقعات لجميع الأماكن", "%s: تغير في الطقس", "اللغة",
            "المظهر", "السماء", "الغروب", "الطبيعة", "منتصف الليل",
            "الأيقونات", "الألوان", "شخصيات", "ملونة", "خطوط"
        },
        { // fr
            "OUI", "PEUT-ÊTRE", "NON", "Prends un parapluie", "Il va neiger, prends un parapluie",
            "Prends-en un au cas où", "Pas besoin de parapluie aujourd'hui",
            "Pluie vers %s", "Neige vers %s", "Risque de précipitations : %d %%", "Quantité : %s mm",
            "Température : %s °C", "%d à %d", "Vent fort, mieux vaut un imperméable",
            "Je consulte les prévisions", "Où es-tu ?", "Je ne trouve pas ta position. Ajoute une ville avec + en haut",
            "Je ne sais pas", "Vérifie ta connexion internet et réessaie",
            "Le service météo ne répond pas, réessaie plus tard", "Source : %s",
            "Ta position", "Ma position", "Actualiser",
            "Ajouter un lieu", "p. ex. Paris", "Pour supprimer un lieu, appuie longuement sur son onglet.", "Chercher", "Annuler",
            "Recherche : %s", "Introuvable", "Je ne trouve pas cette ville",
            "Choisis une ville pour voir les prévisions", "Choisis une ville", "Supprimer %s ?", "Supprimer",
            "Notification", "Notification à %s", "Notification désactivée", "Autoriser les notifications",
            "Aucun lieu choisi", "Changer l'heure", "Changements soudains en journée : %s", "Essayer maintenant",
            "Tout désactiver", "Choisir les lieux", "Autoriser l'activité en arrière-plan", "Notifications pour", "Terminé",
            "Ouvre l'application pour trouver ta position", "Choisis-les dans le menu des notifications",
            "Je n'ai pas pu vérifier les prévisions de tous les lieux", "%s : changement de temps", "Langue",
            "Thème", "Ciel", "Coucher de soleil", "Nature", "Minuit",
            "Icônes", "Couleurs", "Personnages", "En couleur", "Lignes"
        },
        { // pt
            "SIM", "TALVEZ", "NÃO", "Leve um guarda-chuva", "Vai nevar, leve um guarda-chuva",
            "Leve um por precaução", "Hoje você não precisa de guarda-chuva",
            "Chuva por volta de %s", "Neve por volta de %s", "Probabilidade de precipitação: %d%%", "Quantidade: %s mm",
            "Temperatura: %s °C", "%d a %d", "Vento forte, melhor uma capa de chuva",
            "Consultando a previsão", "Onde você está?", "Não encontro sua localização. Adicione uma cidade no + acima",
            "Não sei", "Verifique a internet e tente de novo",
            "O serviço de previsão está fora do ar, tente mais tarde", "Fonte: %s",
            "Sua localização", "Minha localização", "Atualizar",
            "Adicionar um lugar", "ex.: Lisboa", "Para remover um lugar, mantenha a aba dele pressionada.", "Buscar", "Cancelar",
            "Buscando: %s", "Não achei", "Não encontro essa cidade",
            "Escolha uma cidade para ver a previsão", "Escolha uma cidade", "Remover %s?", "Remover",
            "Notificação", "Notificação às %s", "Notificação desativada", "Permitir notificações",
            "Nenhum lugar escolhido", "Mudar o horário", "Mudanças bruscas durante o dia: %s", "Testar agora",
            "Desativar tudo", "Escolher lugares", "Permitir atividade em segundo plano", "Notificações para", "Pronto",
            "Abra o aplicativo para encontrar sua localização", "Escolha no menu de notificações",
            "Não consegui consultar a previsão de todos os lugares", "%s: mudança no tempo", "Idioma",
            "Tema", "Céu", "Pôr do sol", "Natureza", "Meia-noite",
            "Ícones", "Cores", "Personagens", "Coloridos", "Linhas"
        },
        { // ru
            "ДА", "ВОЗМОЖНО", "НЕТ", "Возьми зонт", "Будет снег, возьми зонт",
            "Возьми на всякий случай", "Сегодня зонт не нужен",
            "Дождь около %s", "Снег около %s", "Вероятность осадков: %d %%", "Количество: %s мм",
            "Температура: %s °C", "от %d до %d", "Сильный ветер, лучше дождевик",
            "Проверяю прогноз", "Где ты?", "Не могу определить местоположение. Добавь город через + вверху",
            "Не знаю", "Проверь интернет и попробуй снова",
            "Сервис прогноза сейчас не работает, попробуй позже", "Источник: %s",
            "Твоё местоположение", "Моё местоположение", "Обновить",
            "Добавить место", "напр. Москва", "Чтобы удалить место, удерживай его вкладку.", "Найти", "Отмена",
            "Ищу: %s", "Не найдено", "Не могу найти этот город",
            "Выбери город, чтобы увидеть прогноз", "Выбери город", "Удалить %s?", "Удалить",
            "Уведомление", "Уведомление в %s", "Уведомление выключено", "Разрешить уведомления",
            "Места не выбраны", "Изменить время", "Резкие изменения в течение дня: %s", "Проверить сейчас",
            "Выключить все", "Выбрать места", "Разрешить работу в фоне", "Уведомления для", "Готово",
            "Открой приложение, чтобы определить место", "Выбери их в меню уведомлений",
            "Не удалось проверить прогноз для всех мест", "%s: погода меняется", "Язык",
            "Тема", "Небо", "Закат", "Природа", "Полночь",
            "Значки", "Цвета", "Персонажи", "Цветные", "Линии"
        },
        { // de
            "JA", "VIELLEICHT", "NEIN", "Nimm einen Regenschirm mit", "Es schneit, nimm einen Schirm mit",
            "Nimm sicherheitshalber einen mit", "Heute brauchst du keinen Regenschirm",
            "Regen etwa %s", "Schnee etwa %s", "Niederschlagsrisiko: %d %%", "Menge: %s mm",
            "Temperatur: %s °C", "%d bis %d", "Starker Wind, besser eine Regenjacke",
            "Ich prüfe die Vorhersage", "Wo bist du?", "Ich finde deinen Standort nicht. Füge oben mit + eine Stadt hinzu",
            "Weiß nicht", "Prüfe dein Internet und versuche es erneut",
            "Der Wetterdienst ist gerade nicht erreichbar, versuche es später", "Quelle: %s",
            "Dein Standort", "Mein Standort", "Aktualisieren",
            "Ort hinzufügen", "z. B. Berlin", "Zum Entfernen den Tab des Ortes gedrückt halten.", "Suchen", "Abbrechen",
            "Suche: %s", "Nicht gefunden", "Ich finde diese Stadt nicht",
            "Wähle eine Stadt für die Vorhersage", "Stadt wählen", "%s entfernen?", "Entfernen",
            "Benachrichtigung", "Benachrichtigung um %s", "Benachrichtigung aus", "Benachrichtigungen erlauben",
            "Keine Orte ausgewählt", "Uhrzeit ändern", "Plötzliche Änderungen am Tag: %s", "Jetzt testen",
            "Alles ausschalten", "Orte auswählen", "Hintergrundaktivität erlauben", "Benachrichtigungen für", "Fertig",
            "Öffne die App, damit ich deinen Standort finde", "Wähle sie im Benachrichtigungsmenü",
            "Ich konnte die Vorhersage nicht für alle Orte prüfen", "%s: Wetteränderung", "Sprache",
            "Design", "Himmel", "Sonnenuntergang", "Natur", "Mitternacht",
            "Symbole", "Farben", "Figuren", "Bunt", "Linien"
        }
    };

    static int index(String lang) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(lang)) return i;
        return 0;
    }

    static String get(String lang, K key, Object... args) {
        if (lang.equals("ar")) { // da se vremena i imena ne ispremecu u tekstu zdesna nalijevo
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof String) args[i] = "\u2068" + args[i] + "\u2069";
            }
        }
        // Uvijek kroz format, jer "%%" mora postati "%".
        return String.format(Locale.ROOT, ALL[index(lang)][key.ordinal()], args);
    }

    /** Decimalni zarez ili tacka. */
    static String decimal(String lang, double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return lang.equals("en") || lang.equals("zh") || lang.equals("hi") || lang.equals("ar")
                ? s : s.replace('.', ',');
    }
}
