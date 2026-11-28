#ifndef UNICODE
#define UNICODE
#endif
#ifndef _UNICODE
#define _UNICODE
#endif
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <stdio.h>
#include <stdint.h>
#include <stdlib.h>
#include <wchar.h>

#pragma pack(push, 1)
typedef struct {
    uint64_t rt_offset;
    uint64_t rt_size;
    uint64_t jar_offset;
    uint64_t jar_size;
    char     magic[8]; /* "PVZJAVA1" */
} PayloadFooter;
#pragma pack(pop)

static int file_exists_w(const wchar_t *path) {
    DWORD attr = GetFileAttributesW(path);
    return (attr != INVALID_FILE_ATTRIBUTES) && !(attr & FILE_ATTRIBUTE_DIRECTORY);
}

static uint64_t file_size_w(const wchar_t *path) {
    WIN32_FILE_ATTRIBUTE_DATA fad;
    if (!GetFileAttributesExW(path, GetFileExInfoStandard, &fad)) return 0;
    return ((uint64_t)fad.nFileSizeHigh << 32) | (uint64_t)fad.nFileSizeLow;
}

static int extract_slice_to_file(FILE *src, uint64_t offset, uint64_t size, const wchar_t *destPath) {
    if (_fseeki64(src, (int64_t)offset, SEEK_SET) != 0) return 0;
    FILE *out = _wfopen(destPath, L"wb");
    if (!out) return 0;

    unsigned char *buf = (unsigned char *)malloc(65536);
    if (!buf) {
        fclose(out);
        return 0;
    }

    uint64_t remaining = size;
    int ok = 1;
    while (remaining > 0) {
        size_t chunk = remaining > 65536 ? 65536 : (size_t)remaining;
        if (fread(buf, 1, chunk, src) != chunk) {
            ok = 0;
            break;
        }
        if (fwrite(buf, 1, chunk, out) != chunk) {
            ok = 0;
            break;
        }
        remaining -= chunk;
    }
    free(buf);
    fclose(out);
    return ok;
}

/* Splash window proc for first-run embedded OpenJDK 21 extraction */
static LRESULT CALLBACK SplashWndProc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    if (msg == WM_PAINT) {
        PAINTSTRUCT ps;
        HDC hdc = BeginPaint(hwnd, &ps);
        RECT rc;
        GetClientRect(hwnd, &rc);

        HBRUSH bgBrush = CreateSolidBrush(RGB(58, 36, 18));
        FillRect(hdc, &rc, bgBrush);
        DeleteObject(bgBrush);

        HPEN borderPen = CreatePen(PS_SOLID, 3, RGB(148, 98, 52));
        HGDIOBJ oldPen = SelectObject(hdc, borderPen);
        HGDIOBJ oldBr = SelectObject(hdc, GetStockObject(NULL_BRUSH));
        Rectangle(hdc, 2, 2, rc.right - 2, rc.bottom - 2);
        SelectObject(hdc, oldBr);
        SelectObject(hdc, oldPen);
        DeleteObject(borderPen);

        SetBkMode(hdc, TRANSPARENT);
        HFONT hTitleFont = CreateFontW(24, 0, 0, 0, FW_BOLD, FALSE, FALSE, FALSE,
            DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY,
            DEFAULT_PITCH | FF_SWISS, L"Segoe UI");
        HFONT hSubFont = CreateFontW(16, 0, 0, 0, FW_NORMAL, FALSE, FALSE, FALSE,
            DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY,
            DEFAULT_PITCH | FF_SWISS, L"Segoe UI");

        HGDIOBJ oldFont = SelectObject(hdc, hTitleFont);
        SetTextColor(hdc, RGB(126, 238, 72));
        RECT r1 = {20, 22, rc.right - 20, 58};
        DrawTextW(hdc, L"Plants vs. Zombies — Java Edition", -1, &r1, DT_CENTER | DT_SINGLELINE);

        SelectObject(hdc, hSubFont);
        SetTextColor(hdc, RGB(255, 228, 130));
        RECT r2 = {20, 62, rc.right - 20, 96};
        DrawTextW(hdc, L"Подготовка встроенной Java 21 (только при первом запуске)...", -1, &r2, DT_CENTER | DT_SINGLELINE);

        /* Progress bar visual strip */
        RECT bar = {44, 98, rc.right - 44, 114};
        HBRUSH barBrush = CreateSolidBrush(RGB(86, 184, 56));
        FillRect(hdc, &bar, barBrush);
        DeleteObject(barBrush);

        SelectObject(hdc, oldFont);
        DeleteObject(hTitleFont);
        DeleteObject(hSubFont);
        EndPaint(hwnd, &ps);
        return 0;
    }
    return DefWindowProcW(hwnd, msg, wp, lp);
}

static HWND create_splash_window(HINSTANCE hInst) {
    WNDCLASSW wc;
    ZeroMemory(&wc, sizeof(wc));
    wc.lpfnWndProc = SplashWndProc;
    wc.hInstance = hInst;
    wc.hCursor = LoadCursor(NULL, IDC_WAIT);
    wc.lpszClassName = L"PVZJavaSplashWnd";
    RegisterClassW(&wc);

    int w = 480, h = 138;
    int sx = (GetSystemMetrics(SM_CXSCREEN) - w) / 2;
    int sy = (GetSystemMetrics(SM_CYSCREEN) - h) / 2;

    HWND hwnd = CreateWindowExW(WS_EX_TOPMOST | WS_EX_TOOLWINDOW,
        L"PVZJavaSplashWnd", L"Plants vs. Zombies",
        WS_POPUP | WS_VISIBLE, sx, sy, w, h, NULL, NULL, hInst, NULL);
    if (hwnd) {
        ShowWindow(hwnd, SW_SHOW);
        UpdateWindow(hwnd);
    }
    return hwnd;
}

static void pump_messages(void) {
    MSG msg;
    while (PeekMessageW(&msg, NULL, 0, 0, PM_REMOVE)) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }
}

static int run_hidden_and_wait(wchar_t *cmdLine) {
    STARTUPINFOW si;
    PROCESS_INFORMATION pi;
    ZeroMemory(&si, sizeof(si));
    ZeroMemory(&pi, sizeof(pi));
    si.cb = sizeof(si);
    si.dwFlags = STARTF_USESHOWWINDOW;
    si.wShowWindow = SW_HIDE;

    if (!CreateProcessW(NULL, cmdLine, NULL, NULL, FALSE,
                        CREATE_NO_WINDOW, NULL, NULL, &si, &pi)) {
        return 0;
    }
    while (WaitForSingleObject(pi.hProcess, 35) == WAIT_TIMEOUT) {
        pump_messages();
    }
    DWORD exitCode = 1;
    GetExitCodeProcess(pi.hProcess, &exitCode);
    CloseHandle(pi.hProcess);
    CloseHandle(pi.hThread);
    return (exitCode == 0);
}

static int find_javaw_in_program_files(const wchar_t *vendorDir, wchar_t *outJavaw, size_t cap) {
    wchar_t pattern[MAX_PATH];
    _snwprintf(pattern, MAX_PATH, L"%ls\\*", vendorDir);
    WIN32_FIND_DATAW fd;
    HANDLE hFind = FindFirstFileW(pattern, &fd);
    if (hFind == INVALID_HANDLE_VALUE) return 0;

    int found = 0;
    do {
        if ((fd.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY)
                && wcscmp(fd.cFileName, L".") != 0
                && wcscmp(fd.cFileName, L"..") != 0) {
            wchar_t candidate[MAX_PATH];
            _snwprintf(candidate, MAX_PATH, L"%ls\\%ls\\bin\\javaw.exe", vendorDir, fd.cFileName);
            if (file_exists_w(candidate)) {
                wcsncpy(outJavaw, candidate, cap - 1);
                outJavaw[cap - 1] = L'\0';
                found = 1;
                break;
            }
        }
    } while (FindNextFileW(hFind, &fd));
    FindClose(hFind);
    return found;
}

static int locate_system_javaw(wchar_t *outJavaw, size_t cap) {
    wchar_t javaHome[MAX_PATH];
    DWORD len = GetEnvironmentVariableW(L"JAVA_HOME", javaHome, MAX_PATH);
    if (len > 0 && len < MAX_PATH) {
        wchar_t candidate[MAX_PATH];
        _snwprintf(candidate, MAX_PATH, L"%ls\\bin\\javaw.exe", javaHome);
        if (file_exists_w(candidate)) {
            wcsncpy(outJavaw, candidate, cap - 1);
            return 1;
        }
    }

    const wchar_t *vendors[] = {
        L"C:\\Program Files\\Eclipse Adoptium",
        L"C:\\Program Files\\Java",
        L"C:\\Program Files\\Microsoft",
        L"C:\\Program Files\\BellSoft",
        L"C:\\Program Files\\Amazon Corretto"
    };
    for (size_t i = 0; i < sizeof(vendors) / sizeof(vendors[0]); i++) {
        if (find_javaw_in_program_files(vendors[i], outJavaw, cap)) {
            return 1;
        }
    }

    DWORD sp = SearchPathW(NULL, L"javaw.exe", NULL, (DWORD)cap, outJavaw, NULL);
    return (sp > 0 && sp < cap);
}

int WINAPI wWinMain(HINSTANCE hInst, HINSTANCE hPrev, PWSTR lpCmdLine, int nCmdShow) {
    (void)hPrev; (void)lpCmdLine; (void)nCmdShow;

    /* Enable crisp DPI awareness dynamically */
    HMODULE hUser32 = GetModuleHandleW(L"user32.dll");
    if (hUser32) {
        typedef BOOL (WINAPI *SetProcessDPIAwareFn)(void);
        SetProcessDPIAwareFn fn = (SetProcessDPIAwareFn)GetProcAddress(hUser32, "SetProcessDPIAware");
        if (fn) fn();
    }

    wchar_t exePath[MAX_PATH];
    if (!GetModuleFileNameW(NULL, exePath, MAX_PATH)) {
        return 1;
    }

    FILE *self = _wfopen(exePath, L"rb");
    if (!self) {
        MessageBoxW(NULL, L"Не удалось открыть исполняемый файл игры.", L"Plants vs. Zombies", MB_ICONERROR);
        return 1;
    }

    if (_fseeki64(self, -(int64_t)sizeof(PayloadFooter), SEEK_END) != 0) {
        fclose(self);
        return 1;
    }

    PayloadFooter footer;
    if (fread(&footer, 1, sizeof(footer), self) != sizeof(footer)
            || memcmp(footer.magic, "PVZJAVA1", 8) != 0) {
        fclose(self);
        MessageBoxW(NULL, L"Повреждён архив игры внутри .exe файла.", L"Plants vs. Zombies", MB_ICONERROR);
        return 1;
    }

    /* Resolve %LOCALAPPDATA%\PlantsVsZombiesJava */
    wchar_t appData[MAX_PATH];
    DWORD adLen = GetEnvironmentVariableW(L"LOCALAPPDATA", appData, MAX_PATH);
    if (adLen == 0 || adLen >= MAX_PATH) {
        GetTempPathW(MAX_PATH, appData);
    }

    wchar_t baseDir[MAX_PATH];
    _snwprintf(baseDir, MAX_PATH, L"%ls\\PlantsVsZombiesJava", appData);
    CreateDirectoryW(baseDir, NULL);

    /* Always extract fresh v2.0 PlantsVsZombies-v2.jar (~150 KB, <2ms) */
    wchar_t jarPath[MAX_PATH];
    _snwprintf(jarPath, MAX_PATH, L"%ls\\PlantsVsZombies-v2.jar", baseDir);
    if (!extract_slice_to_file(self, footer.jar_offset, footer.jar_size, jarPath)) {
        if (!file_exists_w(jarPath) || file_size_w(jarPath) != footer.jar_size) {
            fclose(self);
            MessageBoxW(NULL, L"Не удалось распаковать игровой JAR-архив.", L"Plants vs. Zombies 2.0", MB_ICONERROR);
            return 1;
        }
    }

    wchar_t embeddedJavaw[MAX_PATH];
    _snwprintf(embeddedJavaw, MAX_PATH, L"%ls\\jre21\\bin\\javaw.exe", baseDir);

    if (!file_exists_w(embeddedJavaw) && footer.rt_size > 0) {
        HWND splash = create_splash_window(hInst);
        pump_messages();

        wchar_t zipPath[MAX_PATH];
        _snwprintf(zipPath, MAX_PATH, L"%ls\\jre21_pkg.zip", baseDir);
        if (extract_slice_to_file(self, footer.rt_offset, footer.rt_size, zipPath)) {
            pump_messages();
            wchar_t sysDir[MAX_PATH];
            GetSystemDirectoryW(sysDir, MAX_PATH);

            wchar_t tarExe[MAX_PATH];
            _snwprintf(tarExe, MAX_PATH, L"%ls\\tar.exe", sysDir);

            wchar_t cmd[2048];
            if (file_exists_w(tarExe)) {
                _snwprintf(cmd, 2048, L"\"%ls\" -xf \"%ls\" -C \"%ls\"", tarExe, zipPath, baseDir);
                run_hidden_and_wait(cmd);
            }

            if (!file_exists_w(embeddedJavaw)) {
                _snwprintf(cmd, 2048,
                    L"powershell.exe -NoProfile -NonInteractive -WindowStyle Hidden -Command \"Expand-Archive -LiteralPath '%ls' -DestinationPath '%ls' -Force\"",
                    zipPath, baseDir);
                run_hidden_and_wait(cmd);
            }
            DeleteFileW(zipPath);
        }

        if (splash) DestroyWindow(splash);
    }

    fclose(self);

    wchar_t chosenJavaw[MAX_PATH];
    chosenJavaw[0] = L'\0';

    if (file_exists_w(embeddedJavaw)) {
        wcsncpy(chosenJavaw, embeddedJavaw, MAX_PATH - 1);
    } else if (!locate_system_javaw(chosenJavaw, MAX_PATH)) {
        MessageBoxW(NULL,
            L"Для запуска Lite-версии требуется установленная Java 17 или новее (например, Eclipse Adoptium OpenJDK 21),\n"
            L"либо скачайте полную автономную версию PlantsVsZombies.exe со встроенной Java!",
            L"Plants vs. Zombies — Java не найдена", MB_ICONWARNING | MB_OK);
        return 1;
    }

    wchar_t launchCmd[2048];
    _snwprintf(launchCmd, 2048,
        L"\"%ls\" -Dfile.encoding=UTF-8 -Xmx512m -jar \"%ls\"",
        chosenJavaw, jarPath);

    STARTUPINFOW si;
    PROCESS_INFORMATION pi;
    ZeroMemory(&si, sizeof(si));
    ZeroMemory(&pi, sizeof(pi));
    si.cb = sizeof(si);

    if (!CreateProcessW(NULL, launchCmd, NULL, NULL, FALSE,
                        0, NULL, baseDir, &si, &pi)) {
        MessageBoxW(NULL, L"Ошибка при запуске виртуальной машины Java.", L"Plants vs. Zombies", MB_ICONERROR);
        return 1;
    }

    CloseHandle(pi.hProcess);
    CloseHandle(pi.hThread);
    return 0;
}
