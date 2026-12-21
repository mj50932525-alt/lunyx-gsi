package com.example.data

import androidx.compose.ui.graphics.Color
import java.util.Locale

object CppSourceTemplate {

    private fun Float.fmt3(): String = String.format(Locale.US, "%.3f", this)
    private fun Float.fmt1(): String = String.format(Locale.US, "%.1f", this)

    private fun escapeCppString(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun imVec4(color: Color): String =
        "ImVec4(${color.red.fmt3()}f, ${color.green.fmt3()}f, ${color.blue.fmt3()}f, ${color.alpha.fmt3()}f)"

    fun generateMainCpp(config: VisualizerConfig): String {
        val safeExe = escapeCppString(config.executableName.ifBlank { "LunyxCS2SpectatorESP" })
        val safeToken = escapeCppString(config.authToken.ifBlank { "LUNYX-CS2-LOCAL-CHANGE-ME" })
        val port = config.port.coerceIn(1024, 65535)
        val ctVec = imVec4(config.ctColor)
        val tVec = imVec4(config.tColor)
        val lineThickness = config.lineThickness.coerceIn(0.5f, 8.0f).fmt1()
        val boxSize = config.boxSize.coerceIn(12.0f, 96.0f).fmt1()
        val projMode = config.projectionMode.cppValue
        val espEnabled = if (config.espEnabled) "true" else "false"
        val lineEsp = if (config.lineEsp) "true" else "false"
        val boxEsp = if (config.boxEsp) "true" else "false"
        val showNames = if (config.showNames) "true" else "false"
        val showHealth = if (config.showHealth) "true" else "false"
        val showDead = if (config.showDeadPlayers) "true" else "false"
        val panelVisible = if (config.controlPanelOpen) "true" else "false"

        return """
// ============================================================================
//  LUNYX CS2 Spectator ESP — Standalone Windows C++17 Telemetry Visualizer
//  Stack: Win32 + DirectX 11 + Dear ImGui + nlohmann/json + cpp-httplib
//  Data source: Authorized Counter-Strike 2 Game State Integration (GSI) only.
//  Zero memory reading, zero DLL injection, zero in-game overlay hooking.
// ============================================================================

// Include cpp-httplib BEFORE windows.h / d3d11.h to avoid Winsock header conflicts.
#include <httplib.h>
#include <nlohmann/json.hpp>

#include <windows.h>
#include <d3d11.h>
#include <tchar.h>

#include "imgui.h"
#include "imgui_impl_win32.h"
#include "imgui_impl_dx11.h"

#include <algorithm>
#include <array>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <mutex>
#include <sstream>
#include <string>
#include <thread>
#include <vector>

extern IMGUI_IMPL_API LRESULT ImGui_ImplWin32_WndProcHandler(
    HWND hWnd, UINT msg, WPARAM wParam, LPARAM lParam);

namespace {

// ----------------------------------------------------------------------------
//  Configuration (match auth.token and port with cfg/gamestate_integration.cfg)
// ----------------------------------------------------------------------------
constexpr const char* kBindHost = "127.0.0.1";
constexpr int kListenPort = $port;
const std::string g_token = "$safeToken";

constexpr float kFixedWorldRange = 4000.0f;
constexpr auto kStaleTimeout = std::chrono::seconds(4);

// ----------------------------------------------------------------------------
//  Data Structures
// ----------------------------------------------------------------------------
struct PlayerInfo {
    std::string steamId;
    std::string name;
    std::string team;
    int health = 0;
    float x = 0.0f;
    float y = 0.0f;
    float z = 0.0f;
    float fwdX = 0.0f;
    float fwdY = 0.0f;
    bool hasPosition = false;
};

struct SpectatorSnapshot {
    std::string mapName = "Waiting for CS2...";
    std::string mapPhase = "-";
    std::string roundPhase = "-";
    std::vector<PlayerInfo> players;
    uint64_t packetsOk = 0;
    uint64_t packetsAuthRejected = 0;
    uint64_t packetsBadJson = 0;
    std::string lastError;
    std::chrono::steady_clock::time_point lastUpdate{};
    bool hasReceivedPacket = false;
};

struct VisualSettings {
    bool showControlPanel = $panelVisible;
    bool espEnabled = $espEnabled;
    bool lineEsp = $lineEsp;
    bool boxEsp = $boxEsp;
    bool showNames = $showNames;
    bool showHealth = $showHealth;
    bool showDeadPlayers = $showDead;
    float lineThickness = ${lineThickness}f;
    float boxSize = ${boxSize}f;
    int projectionMode = $projMode; // 0 = Auto-Fit, 1 = Fixed 4000u Range
    ImVec4 ctColor = $ctVec;
    ImVec4 tColor = $tVec;
};

enum class ServerState {
    Starting,
    Listening,
    Error
};

// ----------------------------------------------------------------------------
//  Globals
// ----------------------------------------------------------------------------
std::mutex g_stateMutex;
SpectatorSnapshot g_snapshot;
std::atomic<ServerState> g_serverState{ServerState::Starting};
std::string g_serverStatusText = "STARTING...";
httplib::Server* g_httpServer = nullptr;
std::mutex g_serverPtrMutex;

ID3D11Device* g_pd3dDevice = nullptr;
ID3D11DeviceContext* g_pd3dDeviceContext = nullptr;
IDXGISwapChain* g_pSwapChain = nullptr;
ID3D11RenderTargetView* g_mainRenderTargetView = nullptr;
UINT g_resizeWidth = 0;
UINT g_resizeHeight = 0;

// ----------------------------------------------------------------------------
//  Helpers
// ----------------------------------------------------------------------------
bool ParseVec3String(const std::string& raw, float& outX, float& outY, float& outZ) {
    std::string cleaned = raw;
    std::replace(cleaned.begin(), cleaned.end(), ',', ' ');
    std::istringstream iss(cleaned);
    return static_cast<bool>(iss >> outX >> outY >> outZ);
}

ImU32 ToImU32(const ImVec4& c, float alphaScale = 1.0f) {
    ImVec4 scaled = c;
    scaled.w = std::clamp(c.w * alphaScale, 0.0f, 1.0f);
    return ImGui::ColorConvertFloat4ToU32(scaled);
}

void ApplyTacticalTheme() {
    ImGuiStyle& style = ImGui::GetStyle();
    style.WindowRounding = 10.0f;
    style.FrameRounding = 6.0f;
    style.GrabRounding = 6.0f;
    style.PopupRounding = 8.0f;
    style.WindowBorderSize = 1.0f;
    style.FrameBorderSize = 1.0f;
    style.WindowPadding = ImVec2(14.0f, 12.0f);
    style.ItemSpacing = ImVec2(10.0f, 8.0f);

    ImVec4* colors = style.Colors;
    colors[ImGuiCol_WindowBg]         = ImVec4(0.06f, 0.08f, 0.12f, 0.96f);
    colors[ImGuiCol_ChildBg]          = ImVec4(0.08f, 0.11f, 0.16f, 0.90f);
    colors[ImGuiCol_Border]           = ImVec4(0.15f, 0.20f, 0.28f, 1.00f);
    colors[ImGuiCol_FrameBg]          = ImVec4(0.10f, 0.14f, 0.20f, 1.00f);
    colors[ImGuiCol_FrameBgHovered]   = ImVec4(0.14f, 0.19f, 0.27f, 1.00f);
    colors[ImGuiCol_FrameBgActive]    = ImVec4(0.18f, 0.25f, 0.36f, 1.00f);
    colors[ImGuiCol_TitleBg]          = ImVec4(0.05f, 0.07f, 0.10f, 1.00f);
    colors[ImGuiCol_TitleBgActive]    = ImVec4(0.08f, 0.12f, 0.18f, 1.00f);
    colors[ImGuiCol_CheckMark]        = ImVec4(0.30f, 0.65f, 1.00f, 1.00f);
    colors[ImGuiCol_SliderGrab]       = ImVec4(0.30f, 0.65f, 1.00f, 1.00f);
    colors[ImGuiCol_SliderGrabActive] = ImVec4(0.45f, 0.75f, 1.00f, 1.00f);
    colors[ImGuiCol_Button]           = ImVec4(0.14f, 0.21f, 0.31f, 1.00f);
    colors[ImGuiCol_ButtonHovered]    = ImVec4(0.20f, 0.32f, 0.48f, 1.00f);
    colors[ImGuiCol_ButtonActive]     = ImVec4(0.25f, 0.40f, 0.60f, 1.00f);
    colors[ImGuiCol_Header]           = ImVec4(0.14f, 0.21f, 0.31f, 1.00f);
    colors[ImGuiCol_HeaderHovered]    = ImVec4(0.20f, 0.30f, 0.44f, 1.00f);
    colors[ImGuiCol_HeaderActive]     = ImVec4(0.24f, 0.38f, 0.56f, 1.00f);
    colors[ImGuiCol_Text]             = ImVec4(0.92f, 0.94f, 0.97f, 1.00f);
    colors[ImGuiCol_TextDisabled]     = ImVec4(0.45f, 0.52f, 0.62f, 1.00f);
}

// ----------------------------------------------------------------------------
//  DirectX 11 Lifecycle
// ----------------------------------------------------------------------------
void CreateRenderTarget() {
    ID3D11Texture2D* pBackBuffer = nullptr;
    if (SUCCEEDED(g_pSwapChain->GetBuffer(0, IID_PPV_ARGS(&pBackBuffer))) && pBackBuffer) {
        g_pd3dDevice->CreateRenderTargetView(pBackBuffer, nullptr, &g_mainRenderTargetView);
        pBackBuffer->Release();
    }
}

void CleanupRenderTarget() {
    if (g_mainRenderTargetView) {
        g_mainRenderTargetView->Release();
        g_mainRenderTargetView = nullptr;
    }
}

bool CreateDeviceD3D(HWND hWnd) {
    DXGI_SWAP_CHAIN_DESC sd{};
    sd.BufferCount = 2;
    sd.BufferDesc.Width = 0;
    sd.BufferDesc.Height = 0;
    sd.BufferDesc.Format = DXGI_FORMAT_R8G8B8A8_UNORM;
    sd.BufferDesc.RefreshRate.Numerator = 60;
    sd.BufferDesc.RefreshRate.Denominator = 1;
    sd.Flags = DXGI_SWAP_CHAIN_FLAG_ALLOW_MODE_SWITCH;
    sd.BufferUsage = DXGI_USAGE_RENDER_TARGET_OUTPUT;
    sd.OutputWindow = hWnd;
    sd.SampleDesc.Count = 1;
    sd.SampleDesc.Quality = 0;
    sd.Windowed = TRUE;
    sd.SwapEffect = DXGI_SWAP_EFFECT_DISCARD;

    UINT createDeviceFlags = 0;
    D3D_FEATURE_LEVEL featureLevel{};
    const D3D_FEATURE_LEVEL featureLevelArray[2] = {
        D3D_FEATURE_LEVEL_11_0,
        D3D_FEATURE_LEVEL_10_0
    };

    HRESULT res = D3D11CreateDeviceAndSwapChain(
        nullptr, D3D_DRIVER_TYPE_HARDWARE, nullptr, createDeviceFlags,
        featureLevelArray, 2, D3D11_SDK_VERSION, &sd,
        &g_pSwapChain, &g_pd3dDevice, &featureLevel, &g_pd3dDeviceContext);

    if (res == DXGI_ERROR_UNSUPPORTED) {
        res = D3D11CreateDeviceAndSwapChain(
            nullptr, D3D_DRIVER_TYPE_WARP, nullptr, createDeviceFlags,
            featureLevelArray, 2, D3D11_SDK_VERSION, &sd,
            &g_pSwapChain, &g_pd3dDevice, &featureLevel, &g_pd3dDeviceContext);
    }

    if (res != S_OK) {
        return false;
    }

    CreateRenderTarget();
    return true;
}

void CleanupDeviceD3D() {
    CleanupRenderTarget();
    if (g_pSwapChain) { g_pSwapChain->Release(); g_pSwapChain = nullptr; }
    if (g_pd3dDeviceContext) { g_pd3dDeviceContext->Release(); g_pd3dDeviceContext = nullptr; }
    if (g_pd3dDevice) { g_pd3dDevice->Release(); g_pd3dDevice = nullptr; }
}

LRESULT WINAPI WndProc(HWND hWnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    if (ImGui_ImplWin32_WndProcHandler(hWnd, msg, wParam, lParam)) {
        return true;
    }

    switch (msg) {
    case WM_SIZE:
        if (wParam == SIZE_MINIMIZED) {
            return 0;
        }
        g_resizeWidth = static_cast<UINT>(LOWORD(lParam));
        g_resizeHeight = static_cast<UINT>(HIWORD(lParam));
        return 0;
    case WM_SYSCOMMAND:
        if ((wParam & 0xfff0) == SC_KEYMENU) {
            return 0;
        }
        break;
    case WM_DESTROY:
        ::PostQuitMessage(0);
        return 0;
    default:
        break;
    }
    return ::DefWindowProcW(hWnd, msg, wParam, lParam);
}

// ----------------------------------------------------------------------------
//  Local HTTP GSI Server (cpp-httplib + nlohmann/json)
// ----------------------------------------------------------------------------
void HandleGsiPost(const httplib::Request& req, httplib::Response& res) {
    nlohmann::json payload;
    try {
        payload = nlohmann::json::parse(req.body);
    } catch (const std::exception& ex) {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_snapshot.packetsBadJson++;
        g_snapshot.lastError = std::string("JSON parse error: ") + ex.what();
        res.status = 400;
        res.set_content("Bad JSON", "text/plain");
        return;
    }

    if (!payload.is_object()) {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_snapshot.packetsBadJson++;
        g_snapshot.lastError = "Payload root is not a JSON object.";
        res.status = 400;
        res.set_content("Expected JSON object", "text/plain");
        return;
    }

    // Verify GSI auth token
    if (!g_token.empty()) {
        std::string incomingToken;
        if (payload.contains("auth") && payload["auth"].is_object()) {
            const auto& auth = payload["auth"];
            if (auth.contains("token") && auth["token"].is_string()) {
                incomingToken = auth["token"].get<std::string>();
            }
        }
        if (incomingToken != g_token) {
            std::lock_guard<std::mutex> lock(g_stateMutex);
            g_snapshot.packetsAuthRejected++;
            g_snapshot.lastError = "401 Unauthorized: auth.token mismatch with CFG.";
            res.status = 401;
            res.set_content("Unauthorized", "text/plain");
            return;
        }
    }

    std::string mapName = "No active map";
    std::string mapPhase = "-";
    std::string roundPhase = "-";
    std::vector<PlayerInfo> parsedPlayers;

    if (payload.contains("map") && payload["map"].is_object()) {
        const auto& m = payload["map"];
        if (m.contains("name") && m["name"].is_string()) {
            mapName = m["name"].get<std::string>();
        }
        if (m.contains("phase") && m["phase"].is_string()) {
            mapPhase = m["phase"].get<std::string>();
        }
    }

    if (payload.contains("round") && payload["round"].is_object()) {
        const auto& r = payload["round"];
        if (r.contains("phase") && r["phase"].is_string()) {
            roundPhase = r["phase"].get<std::string>();
        }
    }

    if (payload.contains("allplayers") && payload["allplayers"].is_object()) {
        const auto& allPlayers = payload["allplayers"];
        parsedPlayers.reserve(allPlayers.size());
        for (const auto& [steamId, p] : allPlayers.items()) {
            if (!p.is_object()) {
                continue;
            }
            PlayerInfo info;
            info.steamId = steamId;
            if (p.contains("name") && p["name"].is_string()) {
                info.name = p["name"].get<std::string>();
            } else {
                info.name = "Player";
            }
            if (p.contains("team") && p["team"].is_string()) {
                info.team = p["team"].get<std::string>();
            }
            if (p.contains("state") && p["state"].is_object()) {
                const auto& st = p["state"];
                if (st.contains("health") && st["health"].is_number_integer()) {
                    info.health = std::clamp(st["health"].get<int>(), 0, 100);
                }
            }
            if (p.contains("position") && p["position"].is_string()) {
                info.hasPosition = ParseVec3String(
                    p["position"].get<std::string>(), info.x, info.y, info.z);
            }
            if (p.contains("forward") && p["forward"].is_string()) {
                float fz = 0.0f;
                ParseVec3String(p["forward"].get<std::string>(), info.fwdX, info.fwdY, fz);
            }
            parsedPlayers.push_back(std::move(info));
        }

        std::sort(parsedPlayers.begin(), parsedPlayers.end(),
            [](const PlayerInfo& a, const PlayerInfo& b) {
                if (a.team != b.team) return a.team < b.team;
                return a.name < b.name;
            });
    }

    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_snapshot.mapName = std::move(mapName);
        g_snapshot.mapPhase = std::move(mapPhase);
        g_snapshot.roundPhase = std::move(roundPhase);
        g_snapshot.players = std::move(parsedPlayers);
        g_snapshot.packetsOk++;
        g_snapshot.lastError.clear();
        g_snapshot.lastUpdate = std::chrono::steady_clock::now();
        g_snapshot.hasReceivedPacket = true;
    }

    res.status = 200;
    res.set_content("OK", "text/plain");
}

void RunHttpServer() {
    httplib::Server svr;
    svr.set_payload_max_length(2 * 1024 * 1024); // 2 MB cap

    {
        std::lock_guard<std::mutex> lock(g_serverPtrMutex);
        g_httpServer = &svr;
    }

    svr.Post("/", HandleGsiPost);
    svr.Get("/health", [](const httplib::Request&, httplib::Response& res) {
        res.set_content("LUNYX-GSI-OK", "text/plain");
    });

    if (!svr.bind_to_port(kBindHost, kListenPort)) {
        g_serverState.store(ServerState::Error);
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_serverStatusText = "ERROR: PORT " + std::to_string(kListenPort) + " IN USE";
        g_snapshot.lastError = "Failed to bind 127.0.0.1:" + std::to_string(kListenPort) +
                               ". Close the conflicting process or change the port.";
    } else {
        g_serverState.store(ServerState::Listening);
        {
            std::lock_guard<std::mutex> lock(g_stateMutex);
            g_serverStatusText = "LISTENING :" + std::to_string(kListenPort);
        }
        svr.listen_after_bind();
    }

    {
        std::lock_guard<std::mutex> lock(g_serverPtrMutex);
        g_httpServer = nullptr;
    }
}

// ----------------------------------------------------------------------------
//  2D Tactical Spectator Canvas
// ----------------------------------------------------------------------------
void DrawCornerBox(
    ImDrawList* draw, ImVec2 center, float halfSize, ImU32 color, float thickness) {
    const float x0 = center.x - halfSize;
    const float y0 = center.y - halfSize;
    const float x1 = center.x + halfSize;
    const float y1 = center.y + halfSize;
    const float corner = std::max(5.0f, halfSize * 0.55f);

    // Subtle fill + frame
    draw->AddRectFilled(ImVec2(x0, y0), ImVec2(x1, y1), (color & 0x00FFFFFF) | 0x1F000000, 2.0f);
    draw->AddRect(ImVec2(x0, y0), ImVec2(x1, y1), (color & 0x00FFFFFF) | 0x55000000, 2.0f, 0, 1.0f);

    // Crisp tactical corner brackets
    draw->AddLine(ImVec2(x0, y0), ImVec2(x0 + corner, y0), color, thickness);
    draw->AddLine(ImVec2(x0, y0), ImVec2(x0, y0 + corner), color, thickness);
    draw->AddLine(ImVec2(x1, y0), ImVec2(x1 - corner, y0), color, thickness);
    draw->AddLine(ImVec2(x1, y0), ImVec2(x1, y0 + corner), color, thickness);
    draw->AddLine(ImVec2(x0, y1), ImVec2(x0 + corner, y1), color, thickness);
    draw->AddLine(ImVec2(x0, y1), ImVec2(x0, y1 - corner), color, thickness);
    draw->AddLine(ImVec2(x1, y1), ImVec2(x1 - corner, y1), color, thickness);
    draw->AddLine(ImVec2(x1, y1), ImVec2(x1, y1 - corner), color, thickness);
}

void RenderTacticalCanvas(const SpectatorSnapshot& snap, const VisualSettings& cfg) {
    ImDrawList* draw = ImGui::GetBackgroundDrawList();
    const ImVec2 viewportSize = ImGui::GetIO().DisplaySize;
    if (viewportSize.x < 10.0f || viewportSize.y < 10.0f) {
        return;
    }

    const float pad = 28.0f;
    const ImVec2 rectMin(pad, pad + 34.0f);
    const ImVec2 rectMax(viewportSize.x - pad, viewportSize.y - pad);
    const float w = std::max(1.0f, rectMax.x - rectMin.x);
    const float h = std::max(1.0f, rectMax.y - rectMin.y);
    const ImVec2 center(rectMin.x + w * 0.5f, rectMin.y + h * 0.5f);

    // Backdrop panel
    draw->AddRectFilled(rectMin, rectMax, IM_COL32(11, 15, 22, 255), 10.0f);

    // Grid lines
    const ImU32 gridCol = IM_COL32(30, 41, 59, 170);
    const int gridDivs = 8;
    for (int i = 1; i < gridDivs; ++i) {
        const float gx = rectMin.x + (w * i) / gridDivs;
        const float gy = rectMin.y + (h * i) / gridDivs;
        draw->AddLine(ImVec2(gx, rectMin.y), ImVec2(gx, rectMax.y), gridCol, 1.0f);
        draw->AddLine(ImVec2(rectMin.x, gy), ImVec2(rectMax.x, gy), gridCol, 1.0f);
    }

    // Center crosshair axes
    draw->AddLine(ImVec2(center.x, rectMin.y), ImVec2(center.x, rectMax.y), IM_COL32(55, 72, 98, 220), 1.2f);
    draw->AddLine(ImVec2(rectMin.x, center.y), ImVec2(rectMax.x, center.y), IM_COL32(55, 72, 98, 220), 1.2f);
    draw->AddRect(rectMin, rectMax, IM_COL32(42, 56, 78, 255), 10.0f, 0, 1.5f);

    if (!cfg.espEnabled) {
        const char* msg = "VISUALIZATION PAUSED (ENABLE IN CONTROL PANEL)";
        const ImVec2 ts = ImGui::CalcTextSize(msg);
        draw->AddText(ImVec2(center.x - ts.x * 0.5f, center.y - ts.y * 0.5f), IM_COL32(130, 148, 172, 255), msg);
        return;
    }

    // Collect renderable players
    std::vector<const PlayerInfo*> visible;
    visible.reserve(snap.players.size());
    for (const auto& p : snap.players) {
        if (!p.hasPosition) continue;
        if (!cfg.showDeadPlayers && p.health <= 0) continue;
        visible.push_back(&p);
    }

    if (visible.empty()) {
        const char* msg = "Waiting for spectator GSI allplayers telemetry...";
        const ImVec2 ts = ImGui::CalcTextSize(msg);
        draw->AddText(ImVec2(center.x - ts.x * 0.5f, center.y - ts.y * 0.5f), IM_COL32(130, 148, 172, 255), msg);
        return;
    }

    // Compute world-to-screen projection
    float minX = -kFixedWorldRange * 0.5f;
    float maxX =  kFixedWorldRange * 0.5f;
    float minY = -kFixedWorldRange * 0.5f;
    float maxY =  kFixedWorldRange * 0.5f;

    if (cfg.projectionMode == 0 && !visible.empty()) {
        minX = visible[0]->x; maxX = visible[0]->x;
        minY = visible[0]->y; maxY = visible[0]->y;
        for (const auto* p : visible) {
            minX = std::min(minX, p->x);
            maxX = std::max(maxX, p->x);
            minY = std::min(minY, p->y);
            maxY = std::max(maxY, p->y);
        }
        const float spanX = std::max(600.0f, (maxX - minX) * 1.25f);
        const float spanY = std::max(600.0f, (maxY - minY) * 1.25f);
        const float cx = (minX + maxX) * 0.5f;
        const float cy = (minY + maxY) * 0.5f;
        minX = cx - spanX * 0.5f; maxX = cx + spanX * 0.5f;
        minY = cy - spanY * 0.5f; maxY = cy + spanY * 0.5f;
    }

    const float innerPad = 56.0f;
    const float usableW = std::max(1.0f, w - innerPad * 2.0f);
    const float usableH = std::max(1.0f, h - innerPad * 2.0f);
    const float worldSpanX = std::max(1.0f, maxX - minX);
    const float worldSpanY = std::max(1.0f, maxY - minY);
    const float scale = std::min(usableW / worldSpanX, usableH / worldSpanY);
    const float worldMidX = (minX + maxX) * 0.5f;
    const float worldMidY = (minY + maxY) * 0.5f;

    auto toScreen = [&](float wx, float wy) -> ImVec2 {
        return ImVec2(
            center.x + (wx - worldMidX) * scale,
            center.y - (wy - worldMidY) * scale
        );
    };

    const ImVec2 lineAnchor(center.x, rectMax.y - 12.0f);
    const float halfBox = cfg.boxSize * 0.5f;

    for (const auto* p : visible) {
        const ImVec2 pos = toScreen(p->x, p->y);
        const bool isCt = (p->team == "CT");
        const bool isT = (p->team == "T");
        const bool alive = p->health > 0;
        const float alphaScale = alive ? 1.0f : 0.35f;

        const ImVec4 baseColor = isCt ? cfg.ctColor : (isT ? cfg.tColor : ImVec4(0.7f, 0.76f, 0.85f, 1.0f));
        const ImU32 teamCol = ToImU32(baseColor, alphaScale);

        if (cfg.lineEsp) {
            draw->AddLine(lineAnchor, pos, ToImU32(baseColor, alphaScale * 0.55f), cfg.lineThickness);
        }

        if (cfg.boxEsp) {
            DrawCornerBox(draw, pos, halfBox, teamCol, std::max(1.5f, cfg.lineThickness));
        } else {
            draw->AddCircleFilled(pos, 5.0f, teamCol);
        }

        // Optional facing direction tick if GSI provides forward vector
        const float fwdLen = std::hypot(p->fwdX, p->fwdY);
        if (alive && fwdLen > 0.05f) {
            const float nx = p->fwdX / fwdLen;
            const float ny = p->fwdY / fwdLen;
            const ImVec2 tip(pos.x + nx * (halfBox + 10.0f), pos.y - ny * (halfBox + 10.0f));
            draw->AddLine(pos, tip, teamCol, 1.5f);
        }

        // Center pip
        draw->AddCircleFilled(pos, 2.5f, IM_COL32(255, 255, 255, alive ? 235 : 90));

        // Player name label
        if (cfg.showNames) {
            const ImVec2 nameSize = ImGui::CalcTextSize(p->name.c_str());
            const ImVec2 namePos(pos.x - nameSize.x * 0.5f, pos.y - halfBox - nameSize.y - 6.0f);
            draw->AddText(ImVec2(namePos.x + 1.0f, namePos.y + 1.0f), IM_COL32(0, 0, 0, 210), p->name.c_str());
            draw->AddText(namePos, IM_COL32(238, 242, 248, alive ? 255 : 150), p->name.c_str());
        }

        // Health bar & numeric HP
        if (cfg.showHealth) {
            const float barW = std::max(28.0f, cfg.boxSize + 8.0f);
            const float barH = 4.0f;
            const float hpRatio = std::clamp(p->health / 100.0f, 0.0f, 1.0f);
            const ImVec2 bMin(pos.x - barW * 0.5f, pos.y + halfBox + 6.0f);
            const ImVec2 bMax(pos.x + barW * 0.5f, bMin.y + barH);

            ImU32 hpCol = IM_COL32(34, 197, 94, 255);
            if (p->health <= 25) hpCol = IM_COL32(239, 68, 68, 255);
            else if (p->health <= 55) hpCol = IM_COL32(245, 158, 11, 255);

            draw->AddRectFilled(bMin, bMax, IM_COL32(15, 23, 42, 230), 2.0f);
            draw->AddRectFilled(bMin, ImVec2(bMin.x + barW * hpRatio, bMax.y), hpCol, 2.0f);

            char hpBuf[16];
            std::snprintf(hpBuf, sizeof(hpBuf), "%d HP", p->health);
            const ImVec2 hpTs = ImGui::CalcTextSize(hpBuf);
            draw->AddText(ImVec2(pos.x - hpTs.x * 0.5f, bMax.y + 2.0f), IM_COL32(185, 200, 220, 230), hpBuf);
        }
    }
}

void RenderHudHeader(const SpectatorSnapshot& snap, const VisualSettings& cfg, const std::string& serverStatusText) {
    ImDrawList* draw = ImGui::GetBackgroundDrawList();
    const auto now = std::chrono::steady_clock::now();
    const bool isFresh = snap.hasReceivedPacket && (now - snap.lastUpdate) < kStaleTimeout;

    int ctAlive = 0, tAlive = 0;
    for (const auto& p : snap.players) {
        if (p.health > 0) {
            if (p.team == "CT") ctAlive++;
            else if (p.team == "T") tAlive++;
        }
    }

    ImU32 statusCol = IM_COL32(245, 158, 11, 255);
    std::string statusLabel = serverStatusText;
    if (g_serverState.load() == ServerState::Error) {
        statusCol = IM_COL32(239, 68, 68, 255);
    } else if (!snap.lastError.empty() && snap.packetsAuthRejected > 0) {
        statusCol = IM_COL32(239, 68, 68, 255);
        statusLabel = "AUTH ERROR (401)";
    } else if (isFresh) {
        statusCol = IM_COL32(34, 197, 94, 255);
        statusLabel = "LIVE :" + std::to_string(kListenPort);
    }

    draw->AddCircleFilled(ImVec2(38.0f, 29.0f), 5.0f, statusCol);
    char headerBuf[256];
    std::snprintf(
        headerBuf, sizeof(headerBuf),
        "LUNYX GSI  |  %s  |  MAP: %s  |  CT %d : %d T  |  F8: %s",
        statusLabel.c_str(),
        snap.mapName.c_str(),
        ctAlive, tAlive,
        cfg.showControlPanel ? "Hide Panel" : "Show Panel");
    draw->AddText(ImVec2(50.0f, 21.0f), IM_COL32(234, 240, 248, 255), headerBuf);
}

void RenderControlPanel(const SpectatorSnapshot& snap, VisualSettings& cfg, const std::string& serverStatusText) {
    ImGui::SetNextWindowSize(ImVec2(340.0f, 600.0f), ImGuiCond_FirstUseEver);
    ImGui::SetNextWindowPos(ImVec2(40.0f, 76.0f), ImGuiCond_FirstUseEver);

    if (!ImGui::Begin("LUNYX Control Panel [F8]", &cfg.showControlPanel)) {
        ImGui::End();
        return;
    }

    const auto now = std::chrono::steady_clock::now();
    const bool isFresh = snap.hasReceivedPacket && (now - snap.lastUpdate) < kStaleTimeout;

    ImGui::TextColored(
        g_serverState.load() == ServerState::Error ? ImVec4(0.95f, 0.3f, 0.3f, 1.0f) :
        (isFresh ? ImVec4(0.15f, 0.85f, 0.45f, 1.0f) : ImVec4(0.96f, 0.65f, 0.15f, 1.0f)),
        "Status: %s", isFresh ? "CONNECTED (LIVE GSI)" : serverStatusText.c_str());

    ImGui::Text("Map: %s", snap.mapName.c_str());
    ImGui::Text("Players: %zu  |  Packets: %llu",
        snap.players.size(), static_cast<unsigned long long>(snap.packetsOk));

    if (!snap.lastError.empty()) {
        ImGui::TextColored(ImVec4(0.96f, 0.35f, 0.35f, 1.0f), "Error: %s", snap.lastError.c_str());
    }

    ImGui::Separator();
    ImGui::TextUnformatted("VISUALIZATION");
    ImGui::Checkbox("Enable Visualization", &cfg.espEnabled);
    ImGui::Checkbox("Line ESP Markers", &cfg.lineEsp);
    ImGui::Checkbox("Box ESP Markers", &cfg.boxEsp);
    ImGui::Checkbox("Show Player Names", &cfg.showNames);
    ImGui::Checkbox("Show Health Bars", &cfg.showHealth);
    ImGui::Checkbox("Show Eliminated Players", &cfg.showDeadPlayers);

    ImGui::Separator();
    ImGui::TextUnformatted("MARKERS & PROJECTION");
    ImGui::SliderFloat("Line Thickness", &cfg.lineThickness, 1.0f, 5.0f, "%.1f px");
    ImGui::SliderFloat("Box Size", &cfg.boxSize, 16.0f, 64.0f, "%.0f px");

    const char* projItems[] = { "Auto-Fit (Dynamic Bounds)", "Fixed Range (4000u)" };
    ImGui::Combo("Projection Mode", &cfg.projectionMode, projItems, IM_ARRAYSIZE(projItems));

    ImGui::Separator();
    ImGui::TextUnformatted("TEAM COLORS");
    ImGui::ColorEdit4("CT Team Color", reinterpret_cast<float*>(&cfg.ctColor));
    ImGui::ColorEdit4("T Team Color", reinterpret_cast<float*>(&cfg.tColor));

    ImGui::Separator();
    ImGui::TextUnformatted("SPECTATOR ROSTER");
    if (ImGui::BeginTable("roster_table", 3, ImGuiTableFlags_BordersInnerH | ImGuiTableFlags_RowBg | ImGuiTableFlags_ScrollY, ImVec2(0.0f, 150.0f))) {
        ImGui::TableSetupColumn("Team", ImGuiTableColumnFlags_WidthFixed, 42.0f);
        ImGui::TableSetupColumn("Player", ImGuiTableColumnFlags_WidthStretch);
        ImGui::TableSetupColumn("HP", ImGuiTableColumnFlags_WidthFixed, 40.0f);
        ImGui::TableHeadersRow();

        for (const auto& p : snap.players) {
            ImGui::TableNextRow();
            ImGui::TableSetColumnIndex(0);
            ImGui::TextColored(p.team == "CT" ? cfg.ctColor : cfg.tColor, "%s", p.team.c_str());
            ImGui::TableSetColumnIndex(1);
            ImGui::TextUnformatted(p.name.c_str());
            ImGui::TableSetColumnIndex(2);
            ImGui::Text("%d", p.health);
        }
        ImGui::EndTable();
    }

    ImGui::End();
}

} // namespace

// ----------------------------------------------------------------------------
//  Win32 Entry Point
// ----------------------------------------------------------------------------
int APIENTRY wWinMain(HINSTANCE hInstance, HINSTANCE, LPWSTR, int) {
    WNDCLASSEXW wc{};
    wc.cbSize = sizeof(wc);
    wc.style = CS_CLASSDC;
    wc.lpfnWndProc = WndProc;
    wc.hInstance = hInstance;
    wc.lpszClassName = L"${safeExe}WindowClass";
    ::RegisterClassExW(&wc);

    HWND hWnd = ::CreateWindowW(
        wc.lpszClassName,
        L"LUNYX CS2 Spectator GSI Panel",
        WS_OVERLAPPEDWINDOW,
        100, 100, 1280, 760,
        nullptr, nullptr, wc.hInstance, nullptr);

    if (!CreateDeviceD3D(hWnd)) {
        CleanupDeviceD3D();
        ::UnregisterClassW(wc.lpszClassName, wc.hInstance);
        ::MessageBoxW(nullptr, L"Failed to initialize DirectX 11 device.", L"Lunyx GSI Error", MB_ICONERROR);
        return 1;
    }

    ::ShowWindow(hWnd, SW_SHOWDEFAULT);
    ::UpdateWindow(hWnd);

    // Initialize Dear ImGui
    IMGUI_CHECKVERSION();
    ImGui::CreateContext();
    ImGuiIO& io = ImGui::GetIO();
    io.ConfigFlags |= ImGuiConfigFlags_NavEnableKeyboard;
    ApplyTacticalTheme();

    ImGui_ImplWin32_Init(hWnd);
    ImGui_ImplDX11_Init(g_pd3dDevice, g_pd3dDeviceContext);

    // Launch local HTTP GSI server thread
    std::thread serverThread(RunHttpServer);

    VisualSettings settings;
    bool prevF8Down = false;
    bool done = false;

    while (!done) {
        MSG msg{};
        while (::PeekMessageW(&msg, nullptr, 0U, 0U, PM_REMOVE)) {
            ::TranslateMessage(&msg);
            ::DispatchMessageW(&msg);
            if (msg.message == WM_QUIT) {
                done = true;
            }
        }
        if (done) {
            break;
        }

        // Toggle control panel with F8 shortcut (edge-triggered)
        const bool f8Down = (::GetAsyncKeyState(VK_F8) & 0x8000) != 0;
        if (f8Down && !prevF8Down) {
            settings.showControlPanel = !settings.showControlPanel;
        }
        prevF8Down = f8Down;

        // Handle resize cleanly
        if (g_resizeWidth != 0 && g_resizeHeight != 0) {
            CleanupRenderTarget();
            g_pSwapChain->ResizeBuffers(0, g_resizeWidth, g_resizeHeight, DXGI_FORMAT_UNKNOWN, 0);
            g_resizeWidth = 0;
            g_resizeHeight = 0;
            CreateRenderTarget();
        }

        ImGui_ImplDX11_NewFrame();
        ImGui_ImplWin32_NewFrame();
        ImGui::NewFrame();

        SpectatorSnapshot snapCopy;
        std::string statusCopy;
        {
            std::lock_guard<std::mutex> lock(g_stateMutex);
            snapCopy = g_snapshot;
            statusCopy = g_serverStatusText;
        }

        RenderTacticalCanvas(snapCopy, settings);
        RenderHudHeader(snapCopy, settings, statusCopy);
        if (settings.showControlPanel) {
            RenderControlPanel(snapCopy, settings, statusCopy);
        }

        ImGui::Render();
        const float clearColor[4] = { 0.035f, 0.047f, 0.071f, 1.0f };
        g_pd3dDeviceContext->OMSetRenderTargets(1, &g_mainRenderTargetView, nullptr);
        g_pd3dDeviceContext->ClearRenderTargetView(g_mainRenderTargetView, clearColor);
        ImGui_ImplDX11_RenderDrawData(ImGui::GetDrawData());

        g_pSwapChain->Present(1, 0); // VSync ON
    }

    // Graceful HTTP server shutdown
    {
        std::lock_guard<std::mutex> lock(g_serverPtrMutex);
        if (g_httpServer) {
            g_httpServer->stop();
        }
    }
    if (serverThread.joinable()) {
        serverThread.join();
    }

    ImGui_ImplDX11_Shutdown();
    ImGui_ImplWin32_Shutdown();
    ImGui::DestroyContext();
    CleanupDeviceD3D();
    ::DestroyWindow(hWnd);
    ::UnregisterClassW(wc.lpszClassName, wc.hInstance);
    return 0;
}
""".trimIndent() + "\n"
    }
}
