package pvz.model;

import java.util.List;

public class LevelConfig {
    public enum Mode {
        ADVENTURE,
        ENDLESS,
        BOWLING,
        CONVEYOR_BLITZ
    }

    public enum Theme {
        DAY("День — Передний двор"),
        NIGHT("Ночь — Кладбищенский газон"),
        DUSK("Сумерки — Огненный закат");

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
    public final List<ZombieType> zombiePool;
    public final PlantType rewardPlant;
    public final int rewardCoins;
    public final String daveQuote;

    public LevelConfig(int id, String code, String titleRu, Mode mode, Theme theme,
                       int startingSun, int totalWaves, List<Integer> flagWaves,
                       int initialGraves, List<ZombieType> zombiePool,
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
        this.zombiePool = zombiePool;
        this.rewardPlant = rewardPlant;
        this.rewardCoins = rewardCoins;
        this.daveQuote = daveQuote;
    }

    public boolean isSkySunDropping() {
        return mode != Mode.BOWLING && mode != Mode.CONVEYOR_BLITZ && theme != Theme.NIGHT;
    }

    public boolean usesConveyor() {
        return mode == Mode.BOWLING || mode == Mode.CONVEYOR_BLITZ;
    }

    public static final List<LevelConfig> ADVENTURE_LEVELS = List.of(
        new LevelConfig(
            1, "1-1", "Солнечное утро", Mode.ADVENTURE, Theme.DAY,
            200, 6, List.of(6), 0,
            List.of(ZombieType.NORMAL),
            PlantType.WALL_NUT, 120,
            "Привет, сосед! Сначала посади 4-5 Подсолнухов слева, а первых зомби встречай Миной за 25 солнца!"
        ),
        new LevelConfig(
            2, "1-2", "Дорожные конусы", Mode.ADVENTURE, Theme.DAY,
            175, 7, List.of(7), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD),
            PlantType.SQUASH, 140,
            "Зомби надели конусы! Прикрывай стрелков Стеной-орехом и не забывай про Удобрение [Q]!"
        ),
        new LevelConfig(
            3, "1-3", "Прыгуны на газоне", Mode.ADVENTURE, Theme.DAY,
            175, 8, List.of(4, 8), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER),
            PlantType.CHERRY_BOMB, 160,
            "Новый Кабачок за 50 солнца сплющивает любого прыгуна или конусника с одного прыжка!"
        ),
        new LevelConfig(
            4, "1-4", "Железная осада", Mode.ADVENTURE, Theme.DAY,
            175, 9, List.of(5, 9), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD),
            PlantType.REPEATER, 180,
            "Двойной подсолнух выдаёт сразу +50 солнца! Посади пару таких — и солнца хватит на целую армию!"
        ),
        new LevelConfig(
            5, "2-1", "Полночь и грибы", Mode.ADVENTURE, Theme.NIGHT,
            150, 9, List.of(5, 9), 3,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD),
            PlantType.SUN_SHROOM, 180,
            "Ночью солнце с неба не падает, зато Грибы-пыхтелки стоят 0 солнца! Сажай их по КД!"
        ),
        new LevelConfig(
            6, "2-2", "Свежая пресса", Mode.ADVENTURE, Theme.NIGHT,
            150, 10, List.of(5, 10), 4,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.NEWSPAPER),
            PlantType.TORCHWOOD, 200,
            "Солнцегрибы стоят всего 25 солнца, а Зубастик проглатывает газетчика даже без ярости!"
        ),
        new LevelConfig(
            7, "2-3", "Ночной дозор", Mode.ADVENTURE, Theme.NIGHT,
            150, 11, List.of(6, 11), 4,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER),
            PlantType.JALAPENO, 220,
            "Ставь Древофакел ПЕРЕД Горохострелами — обычные горошины превратятся в мощные огненные шары!"
        ),
        new LevelConfig(
            8, "3-1", "Сумеречный разбег", Mode.ADVENTURE, Theme.DUSK,
            200, 11, List.of(6, 11), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL),
            PlantType.THREEPEATER, 240,
            "Футболистов отлично тормозит Морозный горох или выжигает Халапеньо! Загляни также в мою Лавку!"
        ),
        new LevelConfig(
            9, "3-2", "Тройной калибр", Mode.ADVENTURE, Theme.DUSK,
            225, 12, List.of(6, 12), 1,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.FOOTBALL),
            PlantType.MELON_PULT, 260,
            "Трёхстрел кроет сразу ТРИ дорожки, а если поставить перед ними Древофакелы — начнётся огненный шторм!"
        ),
        new LevelConfig(
            10, "3-3", "Финал: Марш Гаргантюа!", Mode.ADVENTURE, Theme.DUSK,
            250, 14, List.of(5, 10, 14), 2,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null, 500,
            "ФИНАЛЬНАЯ БИТВА! Арбузопульта с Удобрением [Q] устраивает арбузный дождь по всему газону! В БОЙ!"
        )
    );

    public static LevelConfig createEndless() {
        return new LevelConfig(
            101, "∞", "Бесконечное выживание", Mode.ENDLESS, Theme.DUSK,
            250, 999, List.of(), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null, 0,
            "Бесконечные волны! Каждая пятая волна — штурм с флагом. Собирай монетки и Удобрение [Q]!"
        );
    }

    public static LevelConfig createBowling() {
        return new LevelConfig(
            102, "B-1", "Мини-игра: Боулинг орехами!", Mode.BOWLING, Theme.DAY,
            0, 11, List.of(6, 11), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER),
            null, 150,
            "БОУЛИНГ ОРЕХАМИ! Ставь катящиеся орехи левее красной линии — рикошеты приносят двойное веселье!"
        );
    }

    public static LevelConfig createConveyorBlitz() {
        return new LevelConfig(
            103, "C-1", "Мини-игра: Конвейерный Беспредел!", Mode.CONVEYOR_BLITZ, Theme.DUSK,
            0, 12, List.of(6, 12), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null, 200,
            "НИКАКОГО СОЛНЦА НЕ НУЖНО! Конвейер сам подаёт Арбузопульты, Трёхстрелы, Факелы и Бомбы — сажай без остановки!"
        );
    }
}
