package pvz.model;

public enum ZombieType {
    NORMAL(
        "Обычный зомби", "Browncoat Zombie",
        200, 0, false, 18.5, 95, 1,
        "Садовый стандартный зомби.",
        "Обожает мозги. Никак не насытится: мозги на завтрак, мозги на обед, мозги в панировке."
    ),
    FLAG(
        "Зомби с флагом", "Flag Zombie",
        200, 0, false, 24.5, 95, 1,
        "Возглавляет огромную волну зомби и шагает заметно быстрее обычных.",
        "Не заблуждайтесь: этот флаг — вовсе не знак перемирия. Он означает «МОЗГИ ВПЕРЕДИ!»."
    ),
    CONEHEAD(
        "Зомби с конусом", "Conehead Zombie",
        200, 360, false, 18.5, 95, 2,
        "Дорожный конус на голове делает его почти втрое живучее обычного зомби.",
        "Шёл по улице, увидел красивый оранжевый конус и надел. Мода требует жертв!"
    ),
    POLE_VAULTER(
        "Зомби с шестом", "Pole Vaulting Zombie",
        340, 0, false, 36.0, 95, 3,
        "Стремительно бежит с шестом и перепрыгивает через ПЕРВОЕ встреченное растение!",
        "Тренировался четыре года ради рекорда газона. Высокие Стены-орехи любит меньше всего."
    ),
    BUCKETHEAD(
        "Зомби с ведром", "Buckethead Zombie",
        200, 900, true, 18.0, 95, 4,
        "Железное ведро даёт мощнейшую броню от обстрела горохом.",
        "Забыл помыть ведро после покраски забора, зато пуленепробиваемость просто отменная!"
    ),
    NEWSPAPER(
        "Газетный зомби", "Newspaper Zombie",
        240, 220, false, 18.0, 110, 5,
        "Прикрывается газетой как щитом. Если порвать газету — впадает в ярость и бежит вдвое быстрее!",
        "Он был в одном слове от разгадки сканворда. Вы правда думали, что он простит потерю газеты?!"
    ),
    FOOTBALL(
        "Футбольный зомби", "Football Zombie",
        240, 1150, true, 32.0, 115, 7,
        "Тяжелобронированный спринтер в шлеме. Огромный запас прочности и высокая скорость!",
        "Выкладывается на поле на все 110%. Правда, понятия не имеет, что такое футбольный мяч."
    ),
    IMP(
        "Чертёнок", "Imp",
        150, 0, false, 33.0, 90, 8,
        "Юркий мелкий зомби, которого Гаргантюа забрасывает глубоко в тыл вашей обороны!",
        "Маленький, шустрый и владеет чёрным поясом по зомби-дзюдо."
    ),
    GARGANTUAR(
        "Гаргантюа", "Gargantuar",
        2600, 0, false, 13.5, 9999, 8,
        "Гигантский босс с телефонным столбом! Расплющивает растения одним ударом и бросает Чертёнка.",
        "Когда Гаргантюа идёт по улице, дрожит асфальт. Мечтает найти ботинки 64-го размера."
    );

    public final String nameRu;
    public final String nameEn;
    public final int baseHp;
    public final int armorHp;
    public final boolean metallicArmor;
    public final double speedPxPerSec;
    public final int dps;
    public final int threatWeight;
    public final String description;
    public final String loreQuote;

    ZombieType(String nameRu, String nameEn, int baseHp, int armorHp, boolean metallicArmor,
               double speedPxPerSec, int dps, int threatWeight,
               String description, String loreQuote) {
        this.nameRu = nameRu;
        this.nameEn = nameEn;
        this.baseHp = baseHp;
        this.armorHp = armorHp;
        this.metallicArmor = metallicArmor;
        this.speedPxPerSec = speedPxPerSec;
        this.dps = dps;
        this.threatWeight = threatWeight;
        this.description = description;
        this.loreQuote = loreQuote;
    }

    public int totalHp() {
        return baseHp + armorHp;
    }
}
