using System;
using System.Diagnostics;
using System.Drawing;
using System.Globalization;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;
using Microsoft.Win32;
using Microsoft.Web.WebView2.Core;
using WebView2Control = Microsoft.Web.WebView2.WinForms.WebView2;

namespace OnePieceWallpaper
{
    internal static class Native
    {
        public const int GWL_STYLE = -16;
        public const int GWL_EXSTYLE = -20;

        public const long WS_CHILD = 0x40000000L;
        public const long WS_POPUP = 0x80000000L;
        public const long WS_CAPTION = 0x00C00000L;
        public const long WS_THICKFRAME = 0x00040000L;
        public const long WS_MINIMIZEBOX = 0x00020000L;
        public const long WS_MAXIMIZEBOX = 0x00010000L;
        public const long WS_SYSMENU = 0x00080000L;

        public const long WS_EX_TRANSPARENT = 0x00000020L;
        public const long WS_EX_TOOLWINDOW = 0x00000080L;
        public const long WS_EX_LAYERED = 0x00080000L;
        public const long WS_EX_NOREDIRECTIONBITMAP = 0x00200000L;
        public const long WS_EX_NOACTIVATE = 0x08000000L;
        public const long WS_EX_APPWINDOW = 0x00040000L;

        public const int LWA_ALPHA = 0x2;
        public const uint SMTO_NORMAL = 0x0000;
        public const uint GA_ROOT = 2;

        public const uint SWP_NOSIZE = 0x0001;
        public const uint SWP_NOMOVE = 0x0002;
        public const uint SWP_NOZORDER = 0x0004;
        public const uint SWP_NOACTIVATE = 0x0010;
        public const uint SWP_FRAMECHANGED = 0x0020;
        public const uint SWP_SHOWWINDOW = 0x0040;

        public const int VK_LBUTTON = 0x01;

        public static readonly IntPtr HWND_BOTTOM = new IntPtr(1);

        [StructLayout(LayoutKind.Sequential)]
        public struct POINT
        {
            public int X;
            public int Y;
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct RECT
        {
            public int Left;
            public int Top;
            public int Right;
            public int Bottom;
        }

        public delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);

        [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
        public static extern IntPtr LoadLibrary(string lpFileName);

        [DllImport("user32.dll", SetLastError = true)]
        public static extern bool SetProcessDpiAwarenessContext(IntPtr dpiContext);

        [DllImport("user32.dll")]
        public static extern bool SetProcessDPIAware();

        [DllImport("user32.dll", CharSet = CharSet.Auto, SetLastError = true)]
        public static extern IntPtr FindWindow(string lpClassName, string lpWindowName);

        [DllImport("user32.dll", CharSet = CharSet.Auto, SetLastError = true)]
        public static extern IntPtr FindWindowEx(IntPtr hwndParent, IntPtr hwndChildAfter, string lpszClass, string lpszWindow);

        [DllImport("user32.dll")]
        public static extern bool EnumWindows(EnumWindowsProc lpEnumFunc, IntPtr lParam);

        [DllImport("user32.dll", SetLastError = true)]
        public static extern IntPtr SendMessageTimeout(
            IntPtr hWnd, uint Msg, IntPtr wParam, IntPtr lParam,
            uint fuFlags, uint uTimeout, out IntPtr lpdwResult);

        [DllImport("user32.dll", SetLastError = true)]
        public static extern IntPtr SetParent(IntPtr hWndChild, IntPtr hWndNewParent);

        [DllImport("user32.dll")]
        public static extern IntPtr GetParent(IntPtr hWnd);

        [DllImport("user32.dll", SetLastError = true)]
        public static extern bool SetWindowPos(
            IntPtr hWnd, IntPtr hWndInsertAfter, int X, int Y, int cx, int cy, uint uFlags);

        [DllImport("user32.dll", EntryPoint = "GetWindowLongPtr", SetLastError = true)]
        public static extern IntPtr GetWindowLongPtr(IntPtr hWnd, int nIndex);

        [DllImport("user32.dll", EntryPoint = "SetWindowLongPtr", SetLastError = true)]
        public static extern IntPtr SetWindowLongPtr(IntPtr hWnd, int nIndex, IntPtr dwNewLong);

        [DllImport("user32.dll", SetLastError = true)]
        public static extern bool SetLayeredWindowAttributes(IntPtr hwnd, uint crKey, byte bAlpha, uint dwFlags);

        [DllImport("user32.dll")]
        public static extern bool GetWindowRect(IntPtr hWnd, out RECT lpRect);

        [DllImport("user32.dll")]
        public static extern bool GetCursorPos(out POINT lpPoint);

        [DllImport("user32.dll")]
        public static extern short GetAsyncKeyState(int vKey);

        [DllImport("user32.dll")]
        public static extern IntPtr WindowFromPoint(POINT point);

        [DllImport("user32.dll")]
        public static extern IntPtr GetAncestor(IntPtr hwnd, uint gaFlags);

        [DllImport("user32.dll")]
        public static extern IntPtr GetForegroundWindow();

        [DllImport("user32.dll", CharSet = CharSet.Auto)]
        public static extern int GetClassName(IntPtr hWnd, StringBuilder lpClassName, int nMaxCount);

        [DllImport("user32.dll")]
        public static extern bool IsWindowVisible(IntPtr hWnd);

        [DllImport("user32.dll")]
        public static extern bool IsIconic(IntPtr hWnd);

        [DllImport("user32.dll")]
        public static extern bool IsWindow(IntPtr hWnd);

        [DllImport("user32.dll")]
        public static extern bool InvalidateRect(IntPtr hWnd, IntPtr lpRect, bool bErase);

        [DllImport("user32.dll", CharSet = CharSet.Auto)]
        public static extern uint RegisterWindowMessage(string lpString);
    }

    internal sealed class SettingsStore
    {
        private readonly string _path;
        public string Mode { get; set; }
        public string HudMode { get; set; }
        public bool ShowQuotes { get; set; }
        public bool VfxHigh { get; set; }
        public bool PauseOnFullscreen { get; set; }

        public SettingsStore(string dir)
        {
            Directory.CreateDirectory(dir);
            _path = Path.Combine(dir, "settings.ini");
            Mode = "rift";
            HudMode = "clean";
            ShowQuotes = true;
            VfxHigh = true;
            PauseOnFullscreen = true;
            Load();
        }

        public void Load()
        {
            if (!File.Exists(_path)) return;
            try
            {
                string[] lines = File.ReadAllLines(_path);
                foreach (string raw in lines)
                {
                    int idx = raw.IndexOf('=');
                    if (idx <= 0) continue;
                    string k = raw.Substring(0, idx).Trim();
                    string v = raw.Substring(idx + 1).Trim();
                    if (k == "Mode" && (v == "rift" || v == "awakened" || v == "pulse"))
                        Mode = v;
                    else if (k == "HudMode" && (v == "clean" || v == "emblem" || v == "none"))
                        HudMode = v;
                    else if (k == "ShowQuotes")
                    {
                        bool b;
                        if (bool.TryParse(v, out b)) ShowQuotes = b;
                    }
                    else if (k == "VfxHigh")
                    {
                        bool b;
                        if (bool.TryParse(v, out b)) VfxHigh = b;
                    }
                    else if (k == "PauseOnFullscreen")
                    {
                        bool b;
                        if (bool.TryParse(v, out b)) PauseOnFullscreen = b;
                    }
                }
            }
            catch { }
        }

        public void Save()
        {
            try
            {
                var sb = new StringBuilder();
                sb.AppendLine("Mode=" + Mode);
                sb.AppendLine("HudMode=" + HudMode);
                sb.AppendLine("ShowQuotes=" + ShowQuotes.ToString());
                sb.AppendLine("VfxHigh=" + VfxHigh.ToString());
                sb.AppendLine("PauseOnFullscreen=" + PauseOnFullscreen.ToString());
                File.WriteAllText(_path, sb.ToString());
            }
            catch { }
        }
    }

    public sealed class WallpaperForm : Form
    {
        private const string StartupRunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
        private const string StartupValueName = "OnePieceGear5Wallpaper";

        private readonly string _appDir;
        private readonly string _launcherScript;
        private readonly string _dataDir;
        private readonly string _logPath;
        private readonly SettingsStore _settings;
        private readonly bool _previewMode;
        private readonly uint _taskbarCreatedMsg;
        private readonly EventWaitHandle _exitSignal;

        private WebView2Control _webView;
        private bool _webReady;
        private NotifyIcon _tray;

        private ToolStripMenuItem _modeRiftItem;
        private ToolStripMenuItem _modeAwakenedItem;
        private ToolStripMenuItem _modePulseItem;
        private ToolStripMenuItem _hudCleanItem;
        private ToolStripMenuItem _hudEmblemItem;
        private ToolStripMenuItem _hudNoneItem;
        private ToolStripMenuItem _showQuotesItem;
        private ToolStripMenuItem _vfxHighItem;
        private ToolStripMenuItem _pauseFsMenuItem;
        private ToolStripMenuItem _startupMenuItem;

        private System.Windows.Forms.Timer _tickTimer;
        private System.Windows.Forms.Timer _watchdogTimer;

        private IntPtr _progman = IntPtr.Zero;
        private IntPtr _workerW = IntPtr.Zero;
        private IntPtr _shellDefView = IntPtr.Zero;
        private bool _isRaisedDesktop = false;
        private bool _attached = false;

        private int _lastCursorX = int.MinValue;
        private int _lastCursorY = int.MinValue;
        private bool _wasLeftDown = false;
        private long _lastClickTicks = 0;
        private int _lastClickX = 0;
        private int _lastClickY = 0;
        private bool _lastPaused = false;
        private Rectangle _targetBounds;

        public WallpaperForm(string appDir, string launcherScript, bool previewMode, EventWaitHandle exitSignal)
        {
            _appDir = appDir;
            _launcherScript = launcherScript;
            _previewMode = previewMode;
            _exitSignal = exitSignal;
            _dataDir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "OnePieceGear5Wallpaper");
            Directory.CreateDirectory(_dataDir);
            _logPath = Path.Combine(_dataDir, "app.log");
            _settings = new SettingsStore(_dataDir);
            _taskbarCreatedMsg = Native.RegisterWindowMessage("TaskbarCreated");

            _targetBounds = Screen.PrimaryScreen.Bounds;

            this.Text = "One Piece — Gear 5 Awakening";
            this.BackColor = Color.FromArgb(4, 6, 12);
            this.StartPosition = FormStartPosition.Manual;

            if (_previewMode)
            {
                this.FormBorderStyle = FormBorderStyle.Sizable;
                this.ShowInTaskbar = true;
                this.Bounds = new Rectangle(120, 80, 1280, 720);
            }
            else
            {
                this.FormBorderStyle = FormBorderStyle.None;
                this.ShowInTaskbar = false;
                this.Location = new Point(-32000, -32000);
                this.Size = new Size(_targetBounds.Width, _targetBounds.Height);
            }

            string icoPath = Path.Combine(_appDir, "OnePieceWallpaper.ico");
            if (File.Exists(icoPath))
            {
                try { this.Icon = new Icon(icoPath); } catch { }
            }

            SetupTray();
            SystemEvents.DisplaySettingsChanged += OnDisplayOrSessionChanged;
            SystemEvents.SessionSwitch += OnSessionSwitch;

            this.Load += OnFormLoad;
            this.FormClosing += OnFormClosing;
        }

        private void Log(string msg)
        {
            try
            {
                File.AppendAllText(_logPath, DateTime.Now.ToString("s") + " " + msg + Environment.NewLine);
            }
            catch { }
        }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                if (!_previewMode)
                {
                    cp.ExStyle |= (int)(Native.WS_EX_TOOLWINDOW | Native.WS_EX_NOACTIVATE);
                }
                return cp;
            }
        }

        protected override void WndProc(ref Message m)
        {
            if (!_previewMode && _taskbarCreatedMsg != 0 && m.Msg == (int)_taskbarCreatedMsg)
            {
                BeginInvoke(new Action(delegate
                {
                    AttachToDesktop();
                }));
            }
            base.WndProc(ref m);
        }

        private void SetupTray()
        {
            var menu = new ContextMenuStrip();

            var header = new ToolStripMenuItem("One Piece — Gear 5 Awakening");
            header.Enabled = false;
            menu.Items.Add(header);

            var awakenNowItem = new ToolStripMenuItem("Trigger Gear 5 Awakening Wave");
            awakenNowItem.Click += delegate
            {
                _settings.Mode = (_settings.Mode == "awakened") ? "rift" : "awakened";
                _settings.Save();
                SyncMenuChecks();
                SendAwaken();
            };
            menu.Items.Add(awakenNowItem);
            menu.Items.Add(new ToolStripSeparator());

            var modeMenu = new ToolStripMenuItem("Wallpaper Mode");
            _modeRiftItem = new ToolStripMenuItem("Hover Rift (Base -> Gear 5)");
            _modeRiftItem.Click += delegate { SetMode("rift"); };
            _modeAwakenedItem = new ToolStripMenuItem("Full Gear 5 Awakened (Hover -> Haki)");
            _modeAwakenedItem.Click += delegate { SetMode("awakened"); };
            _modePulseItem = new ToolStripMenuItem("Drums of Liberation (Auto Pulse)");
            _modePulseItem.Click += delegate { SetMode("pulse"); };
            modeMenu.DropDownItems.Add(_modeRiftItem);
            modeMenu.DropDownItems.Add(_modeAwakenedItem);
            modeMenu.DropDownItems.Add(_modePulseItem);
            menu.Items.Add(modeMenu);

            var hudMenu = new ToolStripMenuItem("HUD Overlay Style");
            _hudCleanItem = new ToolStripMenuItem("Desktop Clean (Corner Clock + Bars)");
            _hudCleanItem.Click += delegate { SetHudMode("clean"); };
            _hudEmblemItem = new ToolStripMenuItem("Compact Status Pill Only");
            _hudEmblemItem.Click += delegate { SetHudMode("emblem"); };
            _hudNoneItem = new ToolStripMenuItem("Pure Art (No Overlay)");
            _hudNoneItem.Click += delegate { SetHudMode("none"); };
            hudMenu.DropDownItems.Add(_hudCleanItem);
            hudMenu.DropDownItems.Add(_hudEmblemItem);
            hudMenu.DropDownItems.Add(_hudNoneItem);
            menu.Items.Add(hudMenu);

            _showQuotesItem = new ToolStripMenuItem("Show Quotes After Transformation");
            _showQuotesItem.Click += delegate
            {
                _settings.ShowQuotes = !_settings.ShowQuotes;
                _settings.Save();
                SyncMenuChecks();
                PushConfig();
            };
            menu.Items.Add(_showQuotesItem);

            var nextQuoteItem = new ToolStripMenuItem("Next Random Quote");
            nextQuoteItem.Click += delegate { SendMessageType("nextQuote"); };
            menu.Items.Add(nextQuoteItem);

            _vfxHighItem = new ToolStripMenuItem("Ultra VFX (Haki Lightning + Clouds)");
            _vfxHighItem.Click += delegate
            {
                _settings.VfxHigh = !_settings.VfxHigh;
                _settings.Save();
                SyncMenuChecks();
                PushConfig();
            };
            menu.Items.Add(_vfxHighItem);

            _pauseFsMenuItem = new ToolStripMenuItem("Pause on Fullscreen Apps");
            _pauseFsMenuItem.Click += delegate
            {
                _settings.PauseOnFullscreen = !_settings.PauseOnFullscreen;
                _settings.Save();
                SyncMenuChecks();
                if (!_settings.PauseOnFullscreen && _lastPaused)
                {
                    _lastPaused = false;
                    PushConfig();
                }
            };
            menu.Items.Add(_pauseFsMenuItem);

            menu.Items.Add(new ToolStripSeparator());

            if (!string.IsNullOrEmpty(_launcherScript) && File.Exists(_launcherScript))
            {
                _startupMenuItem = new ToolStripMenuItem("Start with Windows");
                _startupMenuItem.Checked = IsStartupEnabled();
                _startupMenuItem.Click += delegate
                {
                    bool next = !IsStartupEnabled();
                    SetStartupEnabled(next);
                    _startupMenuItem.Checked = IsStartupEnabled();
                };
                menu.Items.Add(_startupMenuItem);
            }

            if (!_previewMode)
            {
                var reattachItem = new ToolStripMenuItem("Re-attach Desktop Layer");
                reattachItem.Click += delegate { AttachToDesktop(); };
                menu.Items.Add(reattachItem);
            }

            menu.Items.Add(new ToolStripSeparator());

            var exitItem = new ToolStripMenuItem("Exit Wallpaper");
            exitItem.Click += delegate { Close(); };
            menu.Items.Add(exitItem);

            SyncMenuChecks();

            _tray = new NotifyIcon();
            _tray.Text = "One Piece — Gear 5 Awakening (Click tray to transform)";
            _tray.Icon = this.Icon ?? SystemIcons.Application;
            _tray.ContextMenuStrip = menu;
            _tray.Visible = true;
            _tray.MouseClick += delegate(object sender, MouseEventArgs e)
            {
                if (e.Button == MouseButtons.Left)
                {
                    _settings.Mode = (_settings.Mode == "awakened") ? "rift" : "awakened";
                    _settings.Save();
                    SyncMenuChecks();
                    SendAwaken();
                }
            };
        }

        private void SetMode(string m)
        {
            _settings.Mode = m;
            _settings.Save();
            SyncMenuChecks();
            PushConfig();
        }

        private void SetHudMode(string h)
        {
            _settings.HudMode = h;
            _settings.Save();
            SyncMenuChecks();
            PushConfig();
        }

        private void SyncMenuChecks()
        {
            if (_modeRiftItem != null) _modeRiftItem.Checked = (_settings.Mode == "rift");
            if (_modeAwakenedItem != null) _modeAwakenedItem.Checked = (_settings.Mode == "awakened");
            if (_modePulseItem != null) _modePulseItem.Checked = (_settings.Mode == "pulse");
            if (_hudCleanItem != null) _hudCleanItem.Checked = (_settings.HudMode == "clean");
            if (_hudEmblemItem != null) _hudEmblemItem.Checked = (_settings.HudMode == "emblem");
            if (_hudNoneItem != null) _hudNoneItem.Checked = (_settings.HudMode == "none");
            if (_showQuotesItem != null) _showQuotesItem.Checked = _settings.ShowQuotes;
            if (_vfxHighItem != null) _vfxHighItem.Checked = _settings.VfxHigh;
            if (_pauseFsMenuItem != null) _pauseFsMenuItem.Checked = _settings.PauseOnFullscreen;
        }

        private async void OnFormLoad(object sender, EventArgs e)
        {
            try
            {
                string loaderPath = Path.Combine(_appDir, "WebView2Loader.dll");
                if (File.Exists(loaderPath))
                {
                    Native.LoadLibrary(loaderPath);
                }

                string htmlPath = Path.Combine(_appDir, "wallpaper.html");
                if (!File.Exists(htmlPath))
                {
                    MessageBox.Show("Missing wallpaper.html in:\n" + _appDir, "One Piece Wallpaper",
                        MessageBoxButtons.OK, MessageBoxIcon.Error);
                    Close();
                    return;
                }

                string wv2UserData = Path.Combine(_dataDir, _previewMode ? "WebView2_Preview" : "WebView2");
                Directory.CreateDirectory(wv2UserData);

                _webView = new WebView2Control();
                _webView.Dock = DockStyle.Fill;
                _webView.DefaultBackgroundColor = Color.FromArgb(4, 6, 12);
                this.Controls.Add(_webView);

                var env = await CoreWebView2Environment.CreateAsync(null, wv2UserData, null);
                await _webView.EnsureCoreWebView2Async(env);

                _webView.CoreWebView2.IsMuted = true;
                _webView.CoreWebView2.Settings.AreBrowserAcceleratorKeysEnabled = false;
                _webView.CoreWebView2.Settings.AreDefaultContextMenusEnabled = false;
                _webView.CoreWebView2.Settings.IsStatusBarEnabled = false;
                _webView.CoreWebView2.Settings.IsZoomControlEnabled = false;

                _webView.CoreWebView2.SetVirtualHostNameToFolderMapping(
                    "onepiece.local",
                    _appDir,
                    CoreWebView2HostResourceAccessKind.Allow);

                _webView.CoreWebView2.NavigationCompleted += delegate
                {
                    _webReady = true;
                    PushConfig();
                    Log("NavigationCompleted OK");
                };

                _webView.CoreWebView2.Navigate("https://onepiece.local/wallpaper.html");

                if (!_previewMode)
                {
                    AttachToDesktop();
                    CheckWallpaperEngineWarning();
                }

                _tickTimer = new System.Windows.Forms.Timer();
                _tickTimer.Interval = 16;
                _tickTimer.Tick += OnTick;
                _tickTimer.Start();

                if (!_previewMode)
                {
                    _watchdogTimer = new System.Windows.Forms.Timer();
                    _watchdogTimer.Interval = 1500;
                    _watchdogTimer.Tick += OnWatchdogTick;
                    _watchdogTimer.Start();
                }

                Log("Initialized successfully (preview=" + _previewMode + ")");
            }
            catch (Exception ex)
            {
                Log("Startup error: " + ex.ToString());
                if (!_previewMode)
                {
                    MessageBox.Show("Failed to start WebView2 wallpaper:\n\n" + ex.Message,
                        "One Piece Wallpaper", MessageBoxButtons.OK, MessageBoxIcon.Error);
                }
                Close();
            }
        }

        private void CheckWallpaperEngineWarning()
        {
            try
            {
                if (Process.GetProcessesByName("wallpaper64").Length > 0 ||
                    Process.GetProcessesByName("wallpaper32").Length > 0)
                {
                    _tray.ShowBalloonTip(
                        5000,
                        "Wallpaper Engine Detected",
                        "Wallpaper Engine is running and may cover this wallpaper. Pause or exit Wallpaper Engine if you don't see Luffy.",
                        ToolTipIcon.Info);
                }
            }
            catch { }
        }

        private void LocateDesktopLayer()
        {
            _progman = Native.FindWindow("Progman", null);
            _workerW = IntPtr.Zero;
            _shellDefView = IntPtr.Zero;
            _isRaisedDesktop = false;

            if (_progman == IntPtr.Zero) return;

            long progEx = Native.GetWindowLongPtr(_progman, Native.GWL_EXSTYLE).ToInt64();
            _isRaisedDesktop = (progEx & Native.WS_EX_NOREDIRECTIONBITMAP) != 0;

            IntPtr result;
            Native.SendMessageTimeout(
                _progman, 0x052C, new IntPtr(0xD), new IntPtr(0x1),
                Native.SMTO_NORMAL, 1000, out result);

            Native.EnumWindows(delegate(IntPtr topHandle, IntPtr lParam)
            {
                IntPtr defView = Native.FindWindowEx(topHandle, IntPtr.Zero, "SHELLDLL_DefView", null);
                if (defView != IntPtr.Zero)
                {
                    _shellDefView = defView;
                    _workerW = Native.FindWindowEx(IntPtr.Zero, topHandle, "WorkerW", null);
                }
                return true;
            }, IntPtr.Zero);

            if (_isRaisedDesktop)
            {
                if (_shellDefView == IntPtr.Zero)
                    _shellDefView = Native.FindWindowEx(_progman, IntPtr.Zero, "SHELLDLL_DefView", null);
                _workerW = Native.FindWindowEx(_progman, IntPtr.Zero, "WorkerW", null);
            }
        }

        private void AttachToDesktop()
        {
            if (_previewMode || this.IsDisposed || !this.IsHandleCreated) return;

            _targetBounds = Screen.PrimaryScreen.Bounds;
            LocateDesktopLayer();

            IntPtr hwnd = this.Handle;
            if (_progman == IntPtr.Zero)
            {
                this.Bounds = _targetBounds;
                return;
            }

            if (_isRaisedDesktop)
            {
                long style = Native.GetWindowLongPtr(hwnd, Native.GWL_STYLE).ToInt64();
                style = (style & ~(Native.WS_POPUP | Native.WS_CAPTION | Native.WS_THICKFRAME |
                                   Native.WS_MINIMIZEBOX | Native.WS_MAXIMIZEBOX | Native.WS_SYSMENU))
                        | Native.WS_CHILD;
                Native.SetWindowLongPtr(hwnd, Native.GWL_STYLE, new IntPtr(style));

                long exStyle = Native.GetWindowLongPtr(hwnd, Native.GWL_EXSTYLE).ToInt64();
                exStyle = (exStyle & ~Native.WS_EX_APPWINDOW)
                          | Native.WS_EX_LAYERED | Native.WS_EX_TRANSPARENT
                          | Native.WS_EX_TOOLWINDOW | Native.WS_EX_NOACTIVATE;
                Native.SetWindowLongPtr(hwnd, Native.GWL_EXSTYLE, new IntPtr(exStyle));
                Native.SetLayeredWindowAttributes(hwnd, 0, 255, Native.LWA_ALPHA);

                Native.SetParent(hwnd, _progman);

                Native.RECT pRect;
                Native.GetWindowRect(_progman, out pRect);
                int relX = _targetBounds.Left - pRect.Left;
                int relY = _targetBounds.Top - pRect.Top;

                IntPtr insertAfter = _shellDefView != IntPtr.Zero ? _shellDefView : Native.HWND_BOTTOM;
                Native.SetWindowPos(
                    hwnd, insertAfter, relX, relY, _targetBounds.Width, _targetBounds.Height,
                    Native.SWP_NOACTIVATE | Native.SWP_FRAMECHANGED | Native.SWP_SHOWWINDOW);

                if (_workerW != IntPtr.Zero)
                {
                    Native.SetWindowPos(
                        _workerW, Native.HWND_BOTTOM, 0, 0, 0, 0,
                        Native.SWP_NOMOVE | Native.SWP_NOSIZE | Native.SWP_NOACTIVATE);
                }

                _attached = true;
            }
            else if (_workerW != IntPtr.Zero)
            {
                long style = Native.GetWindowLongPtr(hwnd, Native.GWL_STYLE).ToInt64();
                style = (style & ~(Native.WS_POPUP | Native.WS_CAPTION | Native.WS_THICKFRAME |
                                   Native.WS_MINIMIZEBOX | Native.WS_MAXIMIZEBOX | Native.WS_SYSMENU))
                        | Native.WS_CHILD;
                Native.SetWindowLongPtr(hwnd, Native.GWL_STYLE, new IntPtr(style));

                long exStyle = Native.GetWindowLongPtr(hwnd, Native.GWL_EXSTYLE).ToInt64();
                exStyle = (exStyle & ~Native.WS_EX_APPWINDOW)
                          | Native.WS_EX_TRANSPARENT | Native.WS_EX_TOOLWINDOW | Native.WS_EX_NOACTIVATE;
                Native.SetWindowLongPtr(hwnd, Native.GWL_EXSTYLE, new IntPtr(exStyle));

                Native.SetParent(hwnd, _workerW);

                Native.RECT wRect;
                Native.GetWindowRect(_workerW, out wRect);
                int relX = _targetBounds.Left - wRect.Left;
                int relY = _targetBounds.Top - wRect.Top;

                Native.SetWindowPos(
                    hwnd, IntPtr.Zero, relX, relY, _targetBounds.Width, _targetBounds.Height,
                    Native.SWP_NOZORDER | Native.SWP_NOACTIVATE | Native.SWP_FRAMECHANGED | Native.SWP_SHOWWINDOW);

                _attached = true;
            }

            if (_webView != null)
            {
                _webView.Bounds = new Rectangle(0, 0, Math.Max(1, _targetBounds.Width - 1), _targetBounds.Height);
                _webView.Bounds = new Rectangle(0, 0, _targetBounds.Width, _targetBounds.Height);
            }
        }

        private void OnWatchdogTick(object sender, EventArgs e)
        {
            if (_exitSignal != null && _exitSignal.WaitOne(0))
            {
                Close();
                return;
            }

            if (_previewMode || !this.IsHandleCreated) return;

            IntPtr expectedParent = _isRaisedDesktop ? _progman : _workerW;
            if (!_attached || expectedParent == IntPtr.Zero || !Native.IsWindow(expectedParent) ||
                Native.GetParent(this.Handle) != expectedParent)
            {
                AttachToDesktop();
            }
        }

        private void OnDisplayOrSessionChanged(object sender, EventArgs e)
        {
            if (this.IsDisposed || !this.IsHandleCreated) return;
            BeginInvoke(new Action(delegate
            {
                if (_previewMode) return;
                AttachToDesktop();
            }));
        }

        private void OnSessionSwitch(object sender, SessionSwitchEventArgs e)
        {
            if (e.Reason == SessionSwitchReason.SessionUnlock && !_previewMode)
            {
                BeginInvoke(new Action(delegate { AttachToDesktop(); }));
            }
        }

        private bool IsFullscreenAppActive()
        {
            if (!_settings.PauseOnFullscreen || _previewMode) return false;
            IntPtr fg = Native.GetForegroundWindow();
            if (fg == IntPtr.Zero || fg == this.Handle || !Native.IsWindowVisible(fg) || Native.IsIconic(fg))
                return false;

            var cls = new StringBuilder(128);
            Native.GetClassName(fg, cls, cls.Capacity);
            string c = cls.ToString();
            if (c == "Progman" || c == "WorkerW" || c == "Shell_TrayWnd" || c == "SecondaryTrayWnd")
                return false;

            Native.RECT r;
            if (!Native.GetWindowRect(fg, out r)) return false;

            return r.Left <= _targetBounds.Left &&
                   r.Top <= _targetBounds.Top &&
                   r.Right >= _targetBounds.Right &&
                   r.Bottom >= _targetBounds.Bottom;
        }

        private bool IsDesktopPoint(Native.POINT pt)
        {
            IntPtr h = Native.WindowFromPoint(pt);
            if (h == IntPtr.Zero) return false;
            if (h == this.Handle || h == _progman || h == _workerW || h == _shellDefView) return true;
            IntPtr root = Native.GetAncestor(h, Native.GA_ROOT);
            if (root == _progman || root == _workerW || root == this.Handle) return true;
            var cls = new StringBuilder(64);
            Native.GetClassName(h, cls, cls.Capacity);
            string c = cls.ToString();
            return c == "SysListView32" || c == "SHELLDLL_DefView" || c == "WorkerW" || c == "Progman";
        }

        private void OnTick(object sender, EventArgs e)
        {
            if (_exitSignal != null && _exitSignal.WaitOne(0))
            {
                Close();
                return;
            }

            if (!_webReady || _webView == null || _webView.CoreWebView2 == null) return;

            bool shouldPause = IsFullscreenAppActive();
            if (shouldPause != _lastPaused)
            {
                _lastPaused = shouldPause;
                PushConfig();
            }
            if (shouldPause) return;

            Native.POINT pt;
            if (!Native.GetCursorPos(out pt)) return;

            Rectangle bounds = _previewMode ? this.RectangleToScreen(this.ClientRectangle) : _targetBounds;
            if (bounds.Width <= 0 || bounds.Height <= 0) return;

            bool inside = pt.X >= bounds.Left && pt.X <= bounds.Right &&
                          pt.Y >= bounds.Top && pt.Y <= bounds.Bottom;

            if (inside && (pt.X != _lastCursorX || pt.Y != _lastCursorY))
            {
                _lastCursorX = pt.X;
                _lastCursorY = pt.Y;

                double nx = (pt.X - bounds.Left) / (double)bounds.Width;
                double ny = (pt.Y - bounds.Top) / (double)bounds.Height;
                string json = string.Format(
                    CultureInfo.InvariantCulture,
                    "{{\"type\":\"cursor\",\"nx\":{0:0.00000},\"ny\":{1:0.00000}}}",
                    nx, ny);

                try { _webView.CoreWebView2.PostWebMessageAsJson(json); } catch { }
            }

            // Detect desktop left clicks for Haki shockwaves & double-click Full Awakening
            if (!_previewMode && inside)
            {
                bool leftDown = (Native.GetAsyncKeyState(Native.VK_LBUTTON) & 0x8000) != 0;
                if (leftDown && !_wasLeftDown && IsDesktopPoint(pt))
                {
                    long nowTicks = Environment.TickCount & 0x7FFFFFFFL;
                    long dtMs = nowTicks - _lastClickTicks;
                    bool isDouble = dtMs > 0 && dtMs < 380 &&
                                    Math.Abs(pt.X - _lastClickX) < 22 &&
                                    Math.Abs(pt.Y - _lastClickY) < 22;
                    _lastClickTicks = isDouble ? 0 : nowTicks;
                    _lastClickX = pt.X;
                    _lastClickY = pt.Y;

                    double nx = (pt.X - bounds.Left) / (double)bounds.Width;
                    double ny = (pt.Y - bounds.Top) / (double)bounds.Height;
                    string clickJson = string.Format(
                        CultureInfo.InvariantCulture,
                        "{{\"type\":\"click\",\"nx\":{0:0.00000},\"ny\":{1:0.00000},\"doubleClick\":{2}}}",
                        nx, ny, isDouble ? "true" : "false");

                    if (isDouble)
                    {
                        _settings.Mode = (_settings.Mode == "awakened") ? "rift" : "awakened";
                        _settings.Save();
                        SyncMenuChecks();
                    }

                    try { _webView.CoreWebView2.PostWebMessageAsJson(clickJson); } catch { }
                }
                _wasLeftDown = leftDown;
            }
        }

        private void SendAwaken()
        {
            SendMessageType("awaken");
        }

        private void SendMessageType(string msgType)
        {
            if (!_webReady || _webView == null || _webView.CoreWebView2 == null) return;
            try { _webView.CoreWebView2.PostWebMessageAsJson("{\"type\":\"" + msgType + "\"}"); } catch { }
        }

        private void PushConfig()
        {
            if (!_webReady || _webView == null || _webView.CoreWebView2 == null) return;
            string json = string.Format(
                CultureInfo.InvariantCulture,
                "{{\"type\":\"config\",\"mode\":\"{0}\",\"hudMode\":\"{1}\",\"showQuotes\":{2},\"vfxHigh\":{3},\"paused\":{4}}}",
                _settings.Mode,
                _settings.HudMode,
                _settings.ShowQuotes ? "true" : "false",
                _settings.VfxHigh ? "true" : "false",
                _lastPaused ? "true" : "false");

            try { _webView.CoreWebView2.PostWebMessageAsJson(json); } catch { }
        }

        private static bool IsStartupEnabled()
        {
            try
            {
                using (RegistryKey key = Registry.CurrentUser.OpenSubKey(StartupRunKey, false))
                {
                    if (key == null) return false;
                    object val = key.GetValue(StartupValueName);
                    return val != null && !string.IsNullOrEmpty(val.ToString());
                }
            }
            catch { return false; }
        }

        private void SetStartupEnabled(bool enable)
        {
            try
            {
                using (RegistryKey key = Registry.CurrentUser.CreateSubKey(StartupRunKey))
                {
                    if (key == null) return;
                    if (enable)
                    {
                        string cmd = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -STA -File \"" + _launcherScript + "\"";
                        key.SetValue(StartupValueName, cmd);
                    }
                    else
                    {
                        key.DeleteValue(StartupValueName, false);
                    }
                }
            }
            catch { }
        }

        private void OnFormClosing(object sender, FormClosingEventArgs e)
        {
            try
            {
                SystemEvents.DisplaySettingsChanged -= OnDisplayOrSessionChanged;
                SystemEvents.SessionSwitch -= OnSessionSwitch;
                if (_tickTimer != null) _tickTimer.Stop();
                if (_watchdogTimer != null) _watchdogTimer.Stop();
                if (_tray != null)
                {
                    _tray.Visible = false;
                    _tray.Dispose();
                }
                if (!_previewMode && _progman != IntPtr.Zero)
                {
                    Native.SetParent(this.Handle, IntPtr.Zero);
                    Native.InvalidateRect(_progman, IntPtr.Zero, true);
                    if (_workerW != IntPtr.Zero)
                        Native.InvalidateRect(_workerW, IntPtr.Zero, true);
                }
            }
            catch { }
        }
    }

    public static class Program
    {
        private static Mutex _mutex;
        private static EventWaitHandle _exitSignal;

        public static void Run(string appDir, string launcherScript, bool preview)
        {
            try
            {
                if (!Native.SetProcessDpiAwarenessContext(new IntPtr(-4)))
                    Native.SetProcessDPIAware();
            }
            catch { }

            if (!preview)
            {
                bool createdSignal;
                _exitSignal = new EventWaitHandle(false, EventResetMode.ManualReset, @"Local\OnePieceGear5Wallpaper_ExitSignal", out createdSignal);

                bool created;
                _mutex = new Mutex(true, @"Local\OnePieceGear5Wallpaper_Mutex", out created);
                if (!created)
                {
                    // Signal any previous instance to exit cleanly, then wait briefly to take over
                    _exitSignal.Set();
                    try
                    {
                        if (_mutex.WaitOne(2500))
                        {
                            _exitSignal.Reset();
                        }
                        else
                        {
                            MessageBox.Show(
                                "Another One Piece Wallpaper instance is already running in the system tray. Right-click its tray icon and choose 'Exit Wallpaper', then launch again.",
                                "One Piece Wallpaper", MessageBoxButtons.OK, MessageBoxIcon.Information);
                            return;
                        }
                    }
                    catch (AbandonedMutexException)
                    {
                        _exitSignal.Reset();
                    }
                }
                else
                {
                    _exitSignal.Reset();
                }
            }

            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new WallpaperForm(appDir, launcherScript, preview, _exitSignal));
        }
    }
}
