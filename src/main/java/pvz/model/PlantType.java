package pvz.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public enum PlantType {
    PEASHOOTER(
        "Горохострел", "Peashooter",
        100, 5.8, 300, 1, false,
        new Color(98, 204, 62),
        "Базовая линия обороны: стреляет горошинами по зомби. С Удобрением выпускает пулемётный шквал!",
        "«Секрет успеха? Упорный труд, фотосинтез и плотный завтрак из солнечного света!»"
    ),
    SUNFLOWER(
        "Подсолнух", "Sunflower",
        50, 5.2, 300, 1, false,
        new Color(255, 205, 38),
        "Быстро вырабатывает солнце (каждые 13.5 сек). С Удобрением мгновенно выдаёт +150 солнца!",
        "Не может удержаться и всегда пританцовывает в такт лужайковому джазу."
    ),
    POTATO_MINE(
        "Картофельная мина", "Potato Mine",
        25, 13.5, 300, 1, false,
        new Color(196, 154, 96),
        "Дешёвая мина (всего 25 солнца!): взводится за 9.5 сек и разносит зомби вдребезги.",
        "Идеальна для первых зомби, пока вы спокойно засаживаете газон Подсолнухами!"
    ),
    WALL_NUT(
        "Стена-орех", "Wall-nut",
        50, 15.5, 4000, 2, false,
        new Color(179, 128, 68),
        "Мощный щит на 4000 здоровья! С Удобрением надевает железную рыцарскую броню на 7000 ед.!",
        "«Люди спрашивают, не больно ли, когда меня грызут. Честно? Просто приятно щекочет!»"
    ),
    SQUASH(
        "Кабачок", "Squash",
        50, 15.0, 9999, 3, false,
        new Color(118, 186, 74),
        "Замечает ближайшего зомби, высоко подпрыгивает и сокрушительно сплющивает всю группу!",
        "«Я их сплющу! Сплющу справа, сплющу слева — за 50 солнца лучше сделки не найти!»"
    ),
    SNOW_PEA(
        "Морозный горох", "Snow Pea",
        150, 6.2, 300, 3, false,
        new Color(96, 198, 245),
        "Стреляет ледяными горошинами, замедляя скорость ходьбы и укусов зомби вдвое.",
        "Все говорят, какой он «крутой» и «хладнокровный», а он просто любит зимние шарфы."
    ),
    CHERRY_BOMB(
        "Вишнёвая бомба", "Cherry Bomb",
        150, 24.0, 9999, 4, false,
        new Color(220, 44, 58),
        "Мгновенно подрывает всех зомби в квадрате 3x3 клетки вокруг себя. БАБАХ!",
        "Один брат хочет «взорваться», второй — «детонировать». В итоге сошлись на «БАБАХ!»."
    ),
    TWIN_SUNFLOWER(
        "Двойной подсолнух", "Twin Sunflower",
        125, 8.0, 340, 4, false,
        new Color(255, 188, 24),
        "Выдаёт сразу ДВА солнышка (+50 солнца за цикл)! Лучший генератор экономики!",
        "Две головы думают вдвое светлее — и приносят вдвое больше солнечной энергии."
    ),
    REPEATER(
        "Двойной горохострел", "Repeater",
        175, 6.2, 300, 5, false,
        new Color(62, 172, 48),
        "Выпускает по две горошины за залп! В связке с Древофакелом превращается в огнемёт!",
        "Вырос на суровых улицах пригорода. Ни у кого не спрашивает разрешения."
    ),
    PUFF_SHROOM(
        "Гриб-пыхтелка", "Puff-shroom",
        0, 5.2, 260, 5, false,
        new Color(172, 108, 218),
        "Бесплатный ночной стрелок (0 солнца)! Стреляет спорами на дистанцию 4 клетки.",
        "Узнал о существовании зомби только вчера, но защищает двор за троих."
    ),
    SUN_SHROOM(
        "Солнцегриб", "Sun-shroom",
        25, 5.2, 280, 6, false,
        new Color(242, 216, 86),
        "Стоит всего 25 солнца! Быстро вырастает и приносит полное солнце даже глубокой ночью.",
        "Стесняется яркого дневного света, но ночью сияет как настоящая звезда газона."
    ),
    CHOMPER(
        "Зубастик", "Chomper",
        150, 6.5, 380, 6, false,
        new Color(148, 74, 196),
        "Проглатывает зомби вместе с ведром или шлемом целиком, пережёвывая за 14 секунд.",
        "Его приглашали каскадёром в Голливуд, но агент потребовал слишком много удобрений."
    ),
    TORCHWOOD(
        "Древофакел", "Torchwood",
        150, 6.5, 650, 7, false,
        new Color(238, 124, 34),
        "Поджигает пролетающие сквозь него горошины, удваивая их урон и добавляя огненный сплэш!",
        "Обожает классическую поэзию и запах жареного гороха по утрам."
    ),
    JALAPENO(
        "Халапеньо", "Jalapeno",
        125, 24.0, 9999, 8, false,
        new Color(235, 58, 28),
        "Выжигает стену пламени вдоль ВСЕЙ горизонтальной дорожки!",
        "НЕТТТТ! ОН УЖЕ ЗАКИПАЕТ! СЕЙЧАС РВАНЁТ! Берегите брови!"
    ),
    THREEPEATER(
        "Трёхстрел", "Threepeater",
        275, 7.2, 340, 9, false,
        new Color(82, 194, 54),
        "Стреляет горошинами сразу по ТРЁМ соседним дорожкам одновременно!",
        "Любит настольные игры втроём и терпеть не может, когда головы спорят, куда смотреть."
    ),
    MELON_PULT(
        "Арбузопульта", "Melon-pult",
        275, 7.2, 360, 10, false,
        new Color(74, 168, 72),
        "Навесом метает тяжёлые арбузы с огромным уроном и осколками. С Удобрением — арбузный дождь!",
        "Скромничает насчёт своей мощи, но по статистике его подача — самая сочная на всём газоне."
    ),

    // Special mini-game bowling nuts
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
