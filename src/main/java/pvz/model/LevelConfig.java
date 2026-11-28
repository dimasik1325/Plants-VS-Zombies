package pvz.model;

import java.util.List;

public class LevelConfig {
    public enum Mode {
        ADVENTURE,
        ENDLESS,
        BOWLING,
        CONVEYOR_BLITZ,
        BOSS_REVENGE
    }

    public enum Theme {
        DAY("День — Передний двор"),
        NIGHT("Ночь — Лунный газон"),
        POOL("Бассейн — Задний двор (Вода!)"),
        ROOF("Крыша — Закатный штурм");

        public final String titleRu;

        Theme(String titleRu) {
            this.titleRu = titleRu;
        }
    }

    public final int id;
    public final String code;
    public final String titleRu;
    public final Mode mode;
    public final Theme theme;
    public final int startingSun;
    public final int totalWaves;
    public final List<Integer> flagWaves;
    public final int initialGraves;
    public final boolean hasZombossBoss;
    public final List<ZombieType> zombiePool;
    public final PlantType rewardPlant;
    public final int rewardCoins;
    public final String daveQuote;

    public LevelConfig(int id, String code, String titleRu, Mode mode, Theme theme,
                       int startingSun, int totalWaves, List<Integer> flagWaves,
                       int initialGraves, boolean hasZombossBoss,
                       List<ZombieType> zombiePool,
                       PlantType rewardPlant, int rewardCoins, String daveQuote) {
        this.id = id;
        this.code = code;
        this.titleRu = titleRu;
        this.mode = mode;
        this.theme = theme;
        this.startingSun = startingSun;
        this.totalWaves = totalWaves;
        this.flagWaves = flagWaves;
        this.initialGraves = initialGraves;
        this.hasZombossBoss = hasZombossBoss;
        this.zombiePool = zombiePool;
        this.rewardPlant = rewardPlant;
        this.rewardCoins = rewardCoins;
        this.daveQuote = daveQuote;
    }

    public boolean isSkySunDropping() {
        return !usesConveyor() && theme != Theme.NIGHT;
    }

    public boolean usesConveyor() {
        return mode == Mode.BOWLING || mode == Mode.CONVEYOR_BLITZ || mode == Mode.BOSS_REVENGE;
    }

    /** In POOL biome, central lanes 1 and 2 (0-indexed) are sparkling swimming pool water! */
    public boolean isWaterRow(int row) {
        return theme == Theme.POOL && (row == 1 || row == 2);
    }

    public static final List<LevelConfig> ADVENTURE_LEVELS = List.of(
        // === WORLD 1: SUNNY DAY (1-1 .. 1-4) ===
        new LevelConfig(
            1, "1-1", "Солнечное утро", Mode.ADVENTURE, Theme.DAY,
            200, 6, List.of(6), 0, false,
            List.of(ZombieType.NORMAL),
            PlantType.WALL_NUT, 120,
            "Привет, сосед! Сначала посади 4–5 Подсолнухов слева, а первых зомби встречай Миной за 25 солнца!"
        ),
        new LevelConfig(
            2, "1-2", "Дорожные конусы", Mode.ADVENTURE, Theme.DAY,
            175, 7, List.of(7), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD),
            PlantType.SQUASH, 140,
            "Зомби надели конусы! Прикрывай стрелков Стеной-орехом и не забывай про Удобрение [Q]!"
        ),
        new LevelConfig(
            3, "1-3", "Прыгуны на газоне", Mode.ADVENTURE, Theme.DAY,
            175, 8, List.of(4, 8), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER),
            PlantType.CHERRY_BOMB, 160,
            "Кабачок за 50 солнца сплющивает любого прыгуна или конусника с одного прыжка!"
        ),
        new LevelConfig(
            4, "1-4", "Железная осада", Mode.ADVENTURE, Theme.DAY,
            200, 9, List.of(5, 9), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD),
            PlantType.REPEATER, 180,
            "Двойной подсолнух выдаёт сразу +50 солнца! Посади пару таких — и солнца хватит на целую армию!"
        ),

        // === WORLD 2: MOONLIT NIGHT (2-1 .. 2-3) ===
        new LevelConfig(
            5, "2-1", "Полночь и грибы", Mode.ADVENTURE, Theme.NIGHT,
            150, 9, List.of(5, 9), 3, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD),
            PlantType.SUN_SHROOM, 180,
            "Ночью солнце с неба не падает, зато Грибы-пыхтелки стоят 0 солнца! Сажай их без остановки!"
        ),
        new LevelConfig(
            6, "2-2", "Свежая пресса", Mode.ADVENTURE, Theme.NIGHT,
            150, 10, List.of(5, 10), 4, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.NEWSPAPER),
            PlantType.TORCHWOOD, 200,
            "Солнцегрибы стоят всего 25 солнца, а Зубастик проглатывает газетчика целиком!"
        ),
        new LevelConfig(
            7, "2-3", "Огни полуночи", Mode.ADVENTURE, Theme.NIGHT,
            175, 10, List.of(5, 10), 4, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER),
            PlantType.LILY_PAD, 220,
            "Ставь Древофакел ПЕРЕД Горохострелами — горошины вспыхнут огненными шарами! Дальше идём к Бассейну!"
        ),

        // === WORLD 3: BACKYARD SWIMMING POOL (3-1 .. 3-4) ===
        new LevelConfig(
            8, "3-1", "Заплыв в Бассейне!", Mode.ADVENTURE, Theme.POOL,
            225, 10, List.of(5, 10), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.BUCKETHEAD),
            PlantType.TANGLE_KELP, 220,
            "БАССЕЙН! Две центральные дорожки — вода! Сначала ставь на воду Кувшинку (25 солнца), а на неё — любое растение!"
        ),
        new LevelConfig(
            9, "3-2", "Подводная охота", Mode.ADVENTURE, Theme.POOL,
            225, 11, List.of(6, 11), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.SNORKEL, ZombieType.BUCKETHEAD),
            PlantType.SPIKEWEED, 240,
            "Зомби-ныряльщики плывут под водой! Лови их Водорослью за 25 солнца или бей навесом!"
        ),
        new LevelConfig(
            10, "3-3", "Воздушная тревога!", Mode.ADVENTURE, Theme.POOL,
            250, 11, List.of(6, 11), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.SNORKEL, ZombieType.BALLOON, ZombieType.FOOTBALL),
            PlantType.CATTAIL, 260,
            "На траве ставь Шипокорень, а против шариков скоро откроется самонаводящаяся Кошка-камыш!"
        ),
        new LevelConfig(
            11, "3-4", "Шторм у Бассейна", Mode.ADVENTURE, Theme.POOL,
            250, 12, List.of(6, 12), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.SNORKEL, ZombieType.BALLOON,
                    ZombieType.BUCKETHEAD, ZombieType.ZOMBONI),
            PlantType.DOOM_SHROOM, 280,
            "Кошка-камыш в бассейне простреливает ВСЕ 5 линий и сбивает шары, а Шипокорень взрывает каток Зомбони!"
        ),

        // === WORLD 4: SUNSET ROOFTOP & DR. ZOMBOSS (4-1 .. 4-4) ===
        new LevelConfig(
            12, "4-1", "Битва на Крыше", Mode.ADVENTURE, Theme.ROOF,
            250, 11, List.of(6, 11), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BALLOON, ZombieType.FOOTBALL),
            PlantType.THREEPEATER, 280,
            "Добро пожаловать на Крышу! Новый Гриб Судьбы устраивает настоящий атомный взрыв на пол-экрана!"
        ),
        new LevelConfig(
            13, "4-2", "Катки и Спринтеры", Mode.ADVENTURE, Theme.ROOF,
            250, 12, List.of(6, 12), 0, false,
            List.of(ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL, ZombieType.ZOMBONI, ZombieType.BALLOON),
            PlantType.MELON_PULT, 300,
            "Трёхстрелы с Древофакелами сжигают целые полки зомби, а Шипокорни не дают проехать Зомбони!"
        ),
        new LevelConfig(
            14, "4-3", "Авангард Гигантов", Mode.ADVENTURE, Theme.ROOF,
            275, 13, List.of(6, 13), 0, false,
            List.of(ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL,
                    ZombieType.ZOMBONI, ZombieType.GARGANTUAR),
            PlantType.WINTER_MELON, 350,
            "Арбузопульта + Удобрение [Q] накрывает всю крышу! После этого боя откроется Ледяной Арбуз!"
        ),
        new LevelConfig(
            15, "4-4", "ФИНАЛ: ДОКТОР ЗОМБОСС!", Mode.ADVENTURE, Theme.ROOF,
            350, 12, List.of(6, 12), 0, true,
            List.of(ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL,
                    ZombieType.ZOMBONI, ZombieType.BALLOON, ZombieType.GARGANTUAR),
            null, 800,
            "ДОКТОР ЗОМБОСС В МЕХА-РОБОТЕ! Гаси его Огненные шары Ледяным Арбузом/Горохом, а Ледяные шары — Халапеньо!"
        )
    );

    public static LevelConfig createEndless() {
        return new LevelConfig(
            101, "∞", "Выживание: Бассейн", Mode.ENDLESS, Theme.POOL,
            300, 999, List.of(), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.SNORKEL,
                    ZombieType.BUCKETHEAD, ZombieType.BALLOON, ZombieType.FOOTBALL,
                    ZombieType.ZOMBONI, ZombieType.GARGANTUAR),
            null, 0,
            "Бесконечное выживание у Бассейна! Строй Кошек-камышей, Ледяные арбузы и синие Древофакелы!"
        );
    }

    public static LevelConfig createBowling() {
        return new LevelConfig(
            102, "B-1", "Боулинг Орехами", Mode.BOWLING, Theme.DAY,
            0, 11, List.of(6, 11), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.ZOMBONI),
            null, 180,
            "БОУЛИНГ ОРЕХАМИ! Ставь катящиеся орехи левее красной линии — сбивай толпы рикошетами!"
        );
    }

    public static LevelConfig createConveyorBlitz() {
        return new LevelConfig(
            103, "C-1", "Конвейерный Штурм", Mode.CONVEYOR_BLITZ, Theme.POOL,
            0, 12, List.of(6, 12), 0, false,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.SNORKEL,
                    ZombieType.BUCKETHEAD, ZombieType.BALLOON, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null, 220,
            "КОНВЕЙЕР У БАССЕЙНА! Кувшинки, Кошки-камыши, Ледяные арбузы и Грибы Судьбы идут БЕСПЛАТНО!"
        );
    }

    public static LevelConfig createZombossRevenge() {
        return new LevelConfig(
            104, "Z-1", "БОСС: Месть Доктора Зомбосса!", Mode.BOSS_REVENGE, Theme.ROOF,
            0, 12, List.of(6, 12), 0, true,
            List.of(ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL,
                    ZombieType.ZOMBONI, ZombieType.GARGANTUAR),
            null, 400,
            "КОНВЕЙЕРНАЯ БИТВА С ДОКТОРОМ ЗОМБОССОМ! Туши его Огненные шары Ледяным арбузом, а Ледяные — Халапеньо!"
        );
    }
}
