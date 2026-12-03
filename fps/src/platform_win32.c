// Windows platform layer: fullscreen window, DIB presentation,
// mouse/keyboard input, WinMain entry point.
#include "platform.h"
#include <windows.h>
#include <windowsx.h>
#include <stdlib.h>
#include <string.h>

typedef struct Platform {
    HWND hwnd;
    HDC hdc;
    HDC mem_dc;
    HBITMAP dib;
    BITMAPINFO *bmi;
    uint8_t *dib_pixels;
    LARGE_INTEGER freq;
    LARGE_INTEGER last;
    int running;
    int focused;
    int win_w, win_h;
    POINT last_pt;
    int last_valid;
    Game *game;
    Input *input;
    HHOOK mouse_hook;
} Platform;

static Platform *g_active = NULL;

static LRESULT CALLBACK win_proc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    Platform *p = (Platform *)GetWindowLongPtrA(hwnd, GWLP_USERDATA);
    switch (msg) {
        case WM_DESTROY:
            if (p) p->running = 0;
            PostQuitMessage(0);
            return 0;
        case WM_SIZE:
            if (p) {
                p->win_w = LOWORD(lp);
                p->win_h = HIWORD(lp);
            }
            return 0;
        case WM_ACTIVATE:
            if (p) p->focused = (LOWORD(wp) != WA_INACTIVE);
            return 0;
        case WM_MOUSEMOVE:
            if (p) {
                p->last_pt.x = (LONG)wp;
                p->last_pt.y = (LONG)lp;
                p->last_valid = 1;
            }
            return 0;
        default:
            return DefWindowProcA(hwnd, msg, wp, lp);
    }
}

static LRESULT CALLBACK mouse_hook(int nCode, WPARAM wParam, LPARAM lParam) {
    if (nCode == HC_ACTION && g_active && wParam == WM_MOUSEMOVE) {
        MOUSEHOOKSTRUCT *m = (MOUSEHOOKSTRUCT *)lParam;
        if (g_active->last_valid) {
            LONG dx = m->pt.x - g_active->last_pt.x;
            LONG dy = m->pt.y - g_active->last_pt.y;
            if (dx > 120) dx = 120;
            if (dx < -120) dx = -120;
            if (dy > 120) dy = 120;
            if (dy < -120) dy = -120;
            input_add_mouse(g_active->input, (float)dx, (float)dy);
        }
        g_active->last_pt = m->pt;
        g_active->last_valid = 1;
    }
    return CallNextHookEx(NULL, nCode, wParam, lParam);
}

static const int KEY_VKS[] = {
    'W', 'A', 'S', 'D',
    0x25, 0x26, 0x27, 0x28, // arrows
    0x10,                   // shift
    'R', 0x1B, 0x0D,         // reload, esc, enter
    0x6B, 0x6D, 0xBB, 0xBD,  // +/-
};

Platform *platform_create(Game *g, Input *in, RenderBuffer *rb) {
    (void)rb;
    Platform *p = (Platform *)calloc(1, sizeof(Platform));
    if (!p) return NULL;
    p->game = g;
    p->input = in;

    QueryPerformanceFrequency(&p->freq);

    WNDCLASSA wc = {0};
    wc.lpfnWndProc = win_proc;
    wc.hInstance = GetModuleHandleA(NULL);
    wc.lpszClassName = "ZOFP_CLASS";
    wc.hCursor = LoadCursorA(NULL, IDC_ARROW);
    RegisterClassA(&wc);

    int sw = GetSystemMetrics(SM_CXSCREEN);
    int sh = GetSystemMetrics(SM_CYSCREEN);
    p->win_w = sw;
    p->win_h = sh;

    p->hwnd = CreateWindowExA(0, wc.lpszClassName, "Zombie Outbreak FPS",
                              WS_POPUP | WS_VISIBLE, 0, 0, sw, sh,
                              NULL, NULL, wc.hInstance, NULL);
    if (!p->hwnd) {
        free(p);
        return NULL;
    }
    SetWindowLongPtrA(p->hwnd, GWLP_USERDATA, (LONG_PTR)p);
    ShowWindow(p->hwnd, SW_SHOWMAXIMIZED);
    UpdateWindow(p->hwnd);
    ShowCursor(FALSE);
    SetForegroundWindow(p->hwnd);

    p->hdc = GetDC(p->hwnd);

    p->bmi = (BITMAPINFO *)calloc(1, sizeof(BITMAPINFO));
    p->bmi->bmiHeader.biSize = sizeof(BITMAPINFOHEADER);
    p->bmi->bmiHeader.biWidth = RENDER_W;
    p->bmi->bmiHeader.biHeight = -RENDER_H; // top-down DIB
    p->bmi->bmiHeader.biPlanes = 1;
    p->bmi->bmiHeader.biBitCount = 32;
    p->bmi->bmiHeader.biCompression = BI_RGB;

    p->dib = CreateDIBSection(p->hdc, p->bmi, DIB_RGB_COLORS,
                              (void **)&p->dib_pixels, NULL, 0);
    p->mem_dc = CreateCompatibleDC(p->hdc);
    SelectObject(p->mem_dc, p->dib);
    SetStretchBltMode(p->hdc, COLORONCOLOR);

    // center the mouse reference point
    HDC hdc_tmp = GetDC(p->hwnd);
    POINT pt;
    GetCursorPos(&pt);
    p->last_pt = pt;
    p->last_valid = 1;
    ReleaseDC(p->hwnd, hdc_tmp);

    g_active = p;
    p->mouse_hook = SetWindowsHookExA(WH_MOUSE, mouse_hook,
                                      wc.hInstance, 0);
    QueryPerformanceCounter(&p->last);
    p->running = 1;
    return p;
}

int platform_running(Platform *p) {
    if (!p) return 0;
    // pause when the window loses focus
    if (p->focused == 0 && p->game->state == STATE_PLAYING) {
        p->game->state = STATE_PAUSED;
    }
    return p->running;
}

void platform_poll(Platform *p, Input *in) {
    for (size_t i = 0; i < sizeof(KEY_VKS) / sizeof(KEY_VKS[0]); ++i) {
        int vk = KEY_VKS[i];
        input_set_key(in, vk, (GetAsyncKeyState(vk) & 0x8000) ? 1 : 0);
    }
    in->fire = (GetAsyncKeyState(VK_LBUTTON) & 0x8000) ? 1 : 0;
    if (!p->focused) {
        in->fire = 0;
    }
}

float platform_dt(Platform *p) {
    LARGE_INTEGER now;
    QueryPerformanceCounter(&now);
    double dt = (double)(now.QuadPart - p->last.QuadPart) / (double)p->freq.QuadPart;
    p->last = now;
    if (dt < 0.0) dt = 0.0;
    if (dt > 0.05) dt = 0.05; // clamp big stalls
    return (float)dt;
}

void platform_present(Platform *p, RenderBuffer *rb) {
    memcpy(p->dib_pixels, rb->fb, (size_t)RENDER_W * RENDER_H * 4);
    StretchBlt(p->hdc, 0, 0, p->win_w, p->win_h,
               p->mem_dc, 0, 0, RENDER_W, RENDER_H, SRCCOPY);
}

void platform_destroy(Platform *p) {
    if (!p) return;
    if (p->mouse_hook) {
        UnhookWindowsHookEx(p->mouse_hook);
    }
    g_active = NULL;
    ShowCursor(TRUE);
    if (p->mem_dc) DeleteDC(p->mem_dc);
    if (p->dib) DeleteObject(p->dib);
    if (p->bmi) free(p->bmi);
    if (p->hdc && p->hwnd) ReleaseDC(p->hwnd, p->hdc);
    if (p->hwnd) DestroyWindow(p->hwnd);
    free(p);
}

int WINAPI WinMain(HINSTANCE hInst, HINSTANCE hPrev, LPSTR cmd, int nShow) {
    (void)hPrev; (void)cmd; (void)nShow;

    Game g;
    Input in;
    RenderBuffer rb;
    input_init(&in);
    rb.fb = (uint8_t *)malloc((size_t)RENDER_W * RENDER_H * 4);
    rb.zb = (float *)malloc(RENDER_W * sizeof(float));

    game_init(&g);
    Platform *pf = platform_create(&g, &in, &rb);
    if (!pf) {
        free(rb.fb);
        free(rb.zb);
        return 1;
    }
    game_main(&g, &in, &rb, pf);
    platform_destroy(pf);
    free(rb.fb);
    free(rb.zb);
    return 0;
}
