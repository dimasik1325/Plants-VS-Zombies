package pvz.model;

public enum ZombieType {
    NORMAL(
        "Обычный зомби", "Browncoat Zombie",
        180, 0, false, 13.2, 80, 1,
        "Садовый стандартный зомби.",
        "Обожает мозги. Никак не насытится: мозги на завтрак, мозги на обед, мозги в панировке."
    ),
    FLAG(
        "Зомби с флагом", "Flag Zombie",
        180, 0, false, 17.5, 80, 1,
        "Возглавляет большую волну зомби и шагает чуть быстрее остальных.",
        "Не заблуждайтесь: этот флаг — вовсе не знак перемирия. Он означает «МОЗГИ ВПЕРЕДИ!»."
    ),
    CONEHEAD(
        "Зомби с конусом", "Conehead Zombie",
        180, 260, false, 13.2, 80, 2,
        "Дорожный конус на голове защищает от первых залпов гороха.",
        "Шёл по улице, увидел красивый оранжевый конус и надел. Мода требует жертв!"
    ),
    POLE_VAULTER(
        "Зомби с шестом", "Pole Vaulting Zombie",
        270, 0, false, 26.5, 80, 3,
        "Разбегается с шестом и перепрыгивает через ПЕРВОЕ встреченное растение!",
        "Тренировался четыре года ради рекорда газона. Высокие Стены-орехи любит меньше всего."
    ),
    BUCKETHEAD(
        "Зомби с ведром", "Buckethead Zombie",
        180, 680, true, 12.8, 80, 4,
        "Железное ведро даёт прочную броню. Отлично контрится Кабачком, Миной или Зубастиком!",
        "Забыл помыть ведро после покраски забора, зато пуленепробиваемость просто отменная!"
    ),
    NEWSPAPER(
        "Газетный зомби", "Newspaper Zombie",
        200, 160, false, 13.0, 90, 4,
        "Прикрывается газетой как щитом. Если порвать газету — впадает в ярость и ускоряется!",
        "Он был в одном слове от разгадки сканворда. Вы правда думали, что он простит потерю газеты?!"
    ),
    FOOTBALL(
        "Футбольный зомби", "Football Zombie",
        200, 820, true, 23.5, 95, 6,
        "Тяжелобронированный спринтер в шлеме. Замедляйте Морозным горохом или встречайте бомбами!",
        "Выкладывается на поле на все 110%. Правда, понятия не имеет, что такое футбольный мяч."
    ),
    IMP(
        "Чертёнок", "Imp",
        130, 0, false, 23.5, 75, 2,
        "Юркий мелкий зомби, которого Гаргантюа забрасывает в тыл вашей обороны!",
        "Маленький, шустрый и владеет чёрным поясом по зомби-дзюдо."
    ),
    GARGANTUAR(
        "Гаргантюа", "Gargantuar",
        2100, 0, false, 10.2, 9999, 8,
        "Гигантский босс с телефонным столбом! Расплющивает растения ударом и бросает Чертёнка.",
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
        this.nameEn = nameRu.isEmpty() ? "" : nameEn;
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
