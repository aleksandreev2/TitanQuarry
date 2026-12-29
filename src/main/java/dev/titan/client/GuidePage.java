package dev.titan.client;

/** Reading order, chapter and context-sensitive workshop entry. */
enum GuidePage {
    START("begin","mini_quarry"),
    SHAFT("begin","mini_quarry"),
    TUNNEL("begin","mini_quarry"),
    BOUNDS("begin","quarry"),
    FUEL("begin","mini_quarry"),
    STORAGE("work","mini_quarry"),
    PAUSE("work","mini_quarry"),
    STOPS("work","mini_quarry"),
    HAMMER("service","hammer"),
    MECHANIC("service","hammer"),
    REPAIR("service","hammer"),
    TITAN("tiers","quarry"),
    SUPER("tiers","super_quarry"),
    COLOSSUS("tiers","colossus"),
    CREATIVE("tiers","creative_quarry"),
    MODULES("tiers","turbine"),
    TABLET("work","tablet"),
    SIDE_DRILL("work","side_drill"),
    BEER("extra","beer"),
    TREAT("extra","beer");

    final String id,chapter,recipe;

    GuidePage(String chapter,String recipe) {
        this.id=name().toLowerCase(java.util.Locale.ROOT);
        this.chapter=chapter;
        this.recipe=recipe;
    }
}
