package pvz.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public enum PlantType {
    PEASHOOTER(
        "Горохострел", "Peashooter",
        100, 7.0, 300, 1, false,
        new Color(98, 204, 62),
        "Базовая линия обороны: стреляет горошинами по зомби на своей дорожке.",
        "«Секрет успеха? Упорный труд, фотосинтез и плотный завтрак из солнечного света!»"
    ),
    SUNFLOWER(
        "Подсолнух", "Sunflower",
        50, 7.0, 300, 1, false,
        new Color(255, 205, 38),
        "Вырабатывает дополнительное солнце. Сажайте минимум в один-два ряда!",
        "Не может удержаться и всегда пританцовывает в такт лужайковому джазу."
    ),
    WALL_NUT(
        "Стена-орех", "Wall-nut",
        50, 20.0, 3600, 2, false,
        new Color(179, 128, 68),
        "Обладает крепкой скорлупой и надёжно сдерживает толпу зомби.",
        "«Люди спрашивают, не больно ли, когда меня грызут. Честно? Просто приятно щекочет!»"
    ),
    POTATO_MINE(
        "Картофельная мина", "Potato Mine",
        25, 18.0, 300, 2, false,
        new Color(196, 154, 96),
        "Взрывается при контакте с зомби, но требует 13 секунд на взведение под землёй.",
        "Говорят, Картофельная мина медлительна, но она просто тщательно продумывает бизнес-план."
    ),
    CHERRY_BOMB(
        "Вишнёвая бомба", "Cherry Bomb",
        150, 30.0, 9999, 3, false,
        new Color(220, 44, 58),
        "Мгновенно подрывает всех зомби в квадрате 3x3 клетки вокруг себя. БАБАХ!",
        "Один брат хочет «взорваться», второй — «детонировать». В итоге сошлись на «БАБАХ!»."
    ),
    SNOW_PEA(
        "Морозный горох", "Snow Pea",
        175, 7.5, 300, 3, false,
        new Color(96, 198, 245),
        "Стреляет ледяными горошинами, замедляя скорость ходьбы и укусов зомби вдвое.",
        "Все говорят, какой он «крутой» и «хладнокровный», а он просто любит зимние шарфы."
    ),
    REPEATER(
        "Двойной горохострел", "Repeater",
        200, 7.5, 300, 4, false,
        new Color(62, 172, 48),
        "Выпускает по две горошины за один залп — двойная огневая мощь!",
        "Вырос на суровых улицах пригорода. Ни у кого не спрашивает разрешения — ни у растений, ни у зомби."
    ),
    CHOMPER(
        "Зубастик", "Chomper",
        150, 7.5, 360, 4, false,
        new Color(148, 74, 196),
        "Проглатывает зомби целиком за один укус, но уязвим, пока тщательно пережёвывает.",
        "Его приглашали каскадёром в Голливуд, но агент потребовал слишком много удобрений."
    ),
    PUFF_SHROOM(
        "Гриб-пыхтелка", "Puff-shroom",
        0, 7.0, 260, 5, false,
        new Color(172, 108, 218),
        "Бесплатный ночной стрелок! Стреляет спорами на короткую дистанцию (3.5 клетки).",
        "Узнал о существовании зомби только вчера. До сих пор немного в шоке, но старается изо всех сил."
    ),
    SUN_SHROOM(
        "Солнцегриб", "Sun-shroom",
        25, 7.0, 280, 5, false,
        new Color(242, 216, 86),
        "Сначала даёт маленькое солнце (15), затем вырастает и даёт полное солнце (25).",
        "Стесняется яркого дневного света, но ночью сияет как настоящая звезда газона."
    ),
    JALAPENO(
        "Халапеньо", "Jalapeno",
        125, 32.0, 9999, 6, false,
        new Color(235, 58, 28),
        "Выжигает стену пламени вдоль ВСЕЙ горизонтальной дорожки!",
        "НЕТТТТ! ОН УЖЕ ЗАкипает! СЕЙЧАС РВАНЁТ! Берегите брови!"
    ),
    MELON_PULT(
        "Арбузопульта", "Melon-pult",
        300, 8.5, 340, 7, false,
        new Color(74, 168, 72),
        "Навесом метает тяжёлые арбузы, нанося огромный урон цели и осколочный урон соседям.",
        "Скромничает насчёт своей мощи, но по статистике его подача — самая сочная на всём газоне."
    ),

    // Special mini-game bowling nuts (not shown in regular Almanac deck)
    BOWLING_NUT(
        "Шар-орех", "Bowling Wall-nut",
        0, 0.0, 9999, 99, true,
        new Color(179, 128, 68),
        "Катится по дорожке и рикошетит по диагонали от каждого сбитого зомби!",
        "Страйк гарантирован!"
    ),
    EXPLODE_O_NUT(
        "Взрывной орех", "Explode-o-nut",
        0, 0.0, 9999, 99, true,
        new Color(224, 52, 46),
        "Катится по дорожке и мощно взрывается в радиусе 3x3 при первом столкновении!",
        "Острый как перец, твёрдый как орех."
    );

    public final String nameRu;
    public final String nameEn;
    public final int sunCost;
    public final double cooldownSec;
    public final int maxHp;
    public final int unlockLevel;
    public final boolean specialMinigameOnly;
    public final Color themeColor;
    public final String description;
    public final String loreQuote;

    PlantType(String nameRu, String nameEn, int sunCost, double cooldownSec, int maxHp,
              int unlockLevel, boolean specialMinigameOnly, Color themeColor,
              String description, String loreQuote) {
        this.nameRu = nameRu;
        this.nameEn = nameEn;
        this.sunCost = sunCost;
        this.cooldownSec = cooldownSec;
        this.maxHp = maxHp;
        this.unlockLevel = unlockLevel;
        this.specialMinigameOnly = specialMinigameOnly;
        this.themeColor = themeColor;
        this.description = description;
        this.loreQuote = loreQuote;
    }

    public static List<PlantType> regularPlants() {
        List<PlantType> list = new ArrayList<>();
        for (PlantType t : values()) {
            if (!t.specialMinigameOnly) list.add(t);
        }
        return list;
    }

    public static List<PlantType> unlockedUpTo(int unlockedLevel) {
        List<PlantType> list = new ArrayList<>();
        for (PlantType t : values()) {
            if (!t.specialMinigameOnly && t.unlockLevel <= unlockedLevel) {
                list.add(t);
            }
        }
        return list;
    }
}
