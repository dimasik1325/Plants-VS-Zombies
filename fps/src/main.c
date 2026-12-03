#include "platform.h"

int game_main(Game *g, Input *in, RenderBuffer *rb, Platform *pf) {
    while (platform_running(pf)) {
        platform_poll(pf, in);
        game_update(g, in, platform_dt(pf));
        render_frame(rb, g);
        platform_present(pf, rb);
    }
    return 0;
}
