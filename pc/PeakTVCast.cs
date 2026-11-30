using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Net.Sockets;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace PeakTVCast
{
    class Quality
    {
        public string Name; public int Fps; public string Size;
        public Quality(string name, int fps, string size) { Name = name; Fps = fps; Size = size; }
        public override string ToString() { return Name; }
    }

    static class Config
    {
        static string Dir { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "PeakTVCast"); } }
        static string File_ { get { return Path.Combine(Dir, "config.txt"); } }

        public static Dictionary<string, string> Load()
        {
            var d = new Dictionary<string, string>();
            if (File.Exists(File_))
                foreach (var line in File.ReadAllLines(File_)) { int i = line.IndexOf('='); if (i > 0) d[line.Substring(0, i)] = line.Substring(i + 1); }
            return d;
        }

        public static void Save(Dictionary<string, string> d)
        {
            Directory.CreateDirectory(Dir);
            var lines = new List<string>();
            foreach (var p in d) lines.Add(p.Key + "=" + p.Value);
            File.WriteAllLines(File_, lines.ToArray());
        }

        public static string Get(Dictionary<string, string> d, string key, string fallback) { return d.ContainsKey(key) ? d[key] : fallback; }
    }

    /// <summary>Pairs with the box, then passes the ffmpeg output on to it.</summary>
    class Sender
    {
        TcpClient tcp; Process ffmpeg; volatile bool stopping;
        public event Action<string> Status;
        public event Action<string> Ended;

        public static string FindFfmpeg()
        {
            var dir = new DirectoryInfo(AppDomain.CurrentDomain.BaseDirectory);
            while (dir != null)
            {
                foreach (var rel in new[] { "ffmpeg.exe", @"tools\ffmpeg-dl\ffmpeg-9.1-essentials_build\bin\ffmpeg.exe" })
                {
                    var p = Path.Combine(dir.FullName, rel);
                    if (File.Exists(p)) return p;
                }
                dir = dir.Parent;
            }
            return null;
        }

        public void Start(string host, string code, Quality q, int screen)
        {
            var t = new Thread(delegate () { Run(host, code, q, screen); });
            t.IsBackground = true; t.Start();
        }

        /// <summary>Recording side of VB-CABLE, or null if it is not installed.</summary>
        static string FindCable(string exe)
        {
            var info = new ProcessStartInfo(exe, "-hide_banner -list_devices true -f dshow -i dummy");
            info.UseShellExecute = false; info.CreateNoWindow = true; info.RedirectStandardError = true;
            info.StandardErrorEncoding = Encoding.UTF8;
            using (var p = Process.Start(info))
            {
                var text = p.StandardError.ReadToEnd(); p.WaitForExit(5000);
                var match = System.Text.RegularExpressions.Regex.Match(text, "\"(CABLE Output[^\"]*)\"");
                return match.Success ? match.Groups[1].Value : null;
            }
        }

        void Run(string host, string code, Quality q, int screen)
        {
            string result = "Getrennt";
            var errors = new StringBuilder();
            try
            {
                var exe = FindFfmpeg();
                if (exe == null) throw new Exception("ffmpeg.exe nicht gefunden");
                var config = Config.Load();
                string secret = code.Length > 0 ? code : Config.Get(config, "token." + host, "");
                if (secret.Length == 0) throw new Exception("Bitte den Code eingeben, den die Box anzeigt");
                Report("Verbinde mit " + host + " ...");
                tcp = new TcpClient(); tcp.NoDelay = true;
                var wait = tcp.BeginConnect(host, 5700, null, null);
                if (!wait.AsyncWaitHandle.WaitOne(4000)) throw new Exception("Box nicht erreichbar");
                tcp.EndConnect(wait);
                var net = tcp.GetStream();
                net.ReadTimeout = 6000;
                var hello = Encoding.ASCII.GetBytes("PEAKCAST 1 " + secret + " " + AsciiName() + "\n");
                net.Write(hello, 0, hello.Length);
                var answer = ReadLine(net);
                if (answer == "NO") throw new Exception("Code falsch oder abgelaufen. Neuen Code von der Box eingeben");
                if (answer == "BUSY") throw new Exception("Ein anderes Gerät ist gerade verbunden");
                if (!answer.StartsWith("OK ")) throw new Exception("Keine passende Antwort der Box");
                config["token." + host] = answer.Substring(3); config["host"] = host; Config.Save(config);

                var cable = FindCable(exe);
                // PEAKCAST_SILENCE=1 sends silent audio, to test the sound path without the driver.
                var silence = Environment.GetEnvironmentVariable("PEAKCAST_SILENCE") == "1";
                var note = silence ? "Testton (still)" : cable != null ? "mit Ton: in Windows \"Miracast\" als Ausgabe wählen" : "ohne Ton (VB-CABLE nicht installiert)";

                var args = "-hide_banner -loglevel error -f lavfi -i ddagrab=framerate=" + q.Fps + ":output_idx=" + screen +
                    " -vf \"hwdownload,format=bgra,scale=" + q.Size + ":flags=bicubic,format=yuv420p\"" +
                    " -c:v h264_nvenc -preset p1 -tune ull -profile:v baseline -refs 1 -dpb_size 1 -zerolatency 1 -delay 0 -bf 0" +
                    " -g " + (q.Fps * 2) + " -forced-idr 1 -b:v 12M -maxrate 12M -bufsize " + (12000 / q.Fps) + "k" +
                    " -flush_packets 1 -flvflags no_duration_filesize -f flv pipe:1";
                var info = new ProcessStartInfo(exe, args);
                info.UseShellExecute = false; info.CreateNoWindow = true;
                info.RedirectStandardOutput = true; info.RedirectStandardError = true;
                ffmpeg = Process.Start(info);
                ffmpeg.ErrorDataReceived += delegate (object s, DataReceivedEventArgs e) { if (e.Data != null && errors.Length < 2000) errors.AppendLine(e.Data); };
                ffmpeg.BeginErrorReadLine();
                if (stopping) return;

                // Sound comes from its own ffmpeg process: muxing both in one made the picture drop to ~15 frames.
                // The program merges them, one complete FLV tag at a time.
                var source = ffmpeg.StandardOutput.BaseStream;
                var header = new byte[13];
                if (!ReadFully(source, header, 13)) throw new Exception("Keine Bilddaten. " + errors.ToString().Trim());
                net.Write(header, 0, 13);
                if (silence || cable != null)
                {
                    var input = silence ? "-re -f lavfi -i anullsrc=r=44100:cl=stereo" : "-f dshow -audio_buffer_size 20 -i audio=\"" + cable + "\"";
                    StartSound(exe, input, net);
                }

                var buffer = new byte[2 * 1024 * 1024 + 15];
                long total = 0; var clock = Stopwatch.StartNew(); long last = 0;
                while (!stopping && ReadFully(source, buffer, 11))
                {
                    int size = (buffer[1] << 16) | (buffer[2] << 8) | buffer[3];
                    int length = 11 + size + 4;
                    if (length > buffer.Length || !ReadFully(source, buffer, length, 11)) break;
                    lock (writeLock) net.Write(buffer, 0, length);
                    total += length;
                    if (clock.ElapsedMilliseconds >= 2000)
                    {
                        var heard = Interlocked.Read(ref soundBytes);
                        Report("Verbunden: " + ((total - last) * 8.0 / 1000 / clock.ElapsedMilliseconds).ToString("0.0") + " Mbit/s, " + note + " (" + (heard / 1024) + " kB Ton)");
                        last = total; clock.Restart();
                    }
                }
                if (!stopping) result = "Aufnahme beendet. " + errors.ToString().Trim();
            }
            catch (Exception e) { if (!stopping) result = e.Message + (errors.Length > 0 ? " | " + errors.ToString().Trim() : ""); }
            finally
            {
                Cleanup();
                if (Ended != null) Ended(result);
            }
        }

        readonly object writeLock = new object();
        Process soundProcess; long soundBytes;

        void StartSound(string exe, string input, Stream net)
        {
            var info = new ProcessStartInfo(exe, "-hide_banner -loglevel error " + input + " -f s16le -ar 44100 -ac 2 -flush_packets 1 pipe:1");
            info.UseShellExecute = false; info.CreateNoWindow = true; info.RedirectStandardOutput = true;
            soundProcess = Process.Start(info);
            var t = new Thread(delegate ()
            {
                try
                {
                    // FLV audio tag: type 8, then 0x3F (PCM, 44.1 kHz, 16 bit, stereo) and up to ~23 ms of sound.
                    var tag = new byte[12 + 4096 + 4];
                    var pcm = soundProcess.StandardOutput.BaseStream;
                    int n, rest = 0;
                    while (!stopping && (n = pcm.Read(tag, 12 + rest, 4096 - rest)) > 0)
                    {
                        n += rest; rest = n % 4; n -= rest; // only whole stereo samples
                        if (n == 0) continue;
                        var keep = new byte[rest]; Array.Copy(tag, 12 + n, keep, 0, rest);
                        int size = n + 1;
                        Array.Clear(tag, 0, 11);
                        tag[0] = 8; tag[1] = (byte)(size >> 16); tag[2] = (byte)(size >> 8); tag[3] = (byte)size; tag[11] = 0x3F;
                        Array.Clear(tag, 12 + n, 4);
                        lock (writeLock) net.Write(tag, 0, 12 + n + 4);
                        Interlocked.Add(ref soundBytes, n);
                        Array.Copy(keep, 0, tag, 12, rest);
                    }
                }
                catch (Exception) { } // the picture loop reports a lost connection
            });
            t.IsBackground = true; t.Start();
        }

        static bool ReadFully(Stream s, byte[] buffer, int end, int from = 0)
        {
            while (from < end) { int n = s.Read(buffer, from, end - from); if (n <= 0) return false; from += n; }
            return true;
        }

        void Report(string text) { if (Status != null) Status(text); }

        static string AsciiName()
        {
            var b = new StringBuilder();
            foreach (var c in Environment.MachineName) b.Append(c > 32 && c < 127 ? c : '-');
            return b.ToString();
        }

        static string ReadLine(Stream s)
        {
            var b = new StringBuilder();
            while (b.Length < 200) { int c = s.ReadByte(); if (c < 0 || c == '\n') break; b.Append((char)c); }
            return b.ToString().Trim();
        }

        void Cleanup()
        {
            try { if (ffmpeg != null && !ffmpeg.HasExited) ffmpeg.Kill(); } catch (Exception) { }
            try { if (soundProcess != null && !soundProcess.HasExited) soundProcess.Kill(); } catch (Exception) { }
            try { if (tcp != null) tcp.Close(); } catch (Exception) { }
        }

        public void Stop() { stopping = true; Cleanup(); }
    }

    /// <summary>Which screen is the virtual one, and which number ffmpeg (ddagrab) uses for a screen.</summary>
    static class Displays
    {
        [System.Runtime.InteropServices.StructLayout(System.Runtime.InteropServices.LayoutKind.Sequential, CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
        struct DisplayDevice
        {
            public int Size;
            [System.Runtime.InteropServices.MarshalAs(System.Runtime.InteropServices.UnmanagedType.ByValTStr, SizeConst = 32)] public string Name;
            [System.Runtime.InteropServices.MarshalAs(System.Runtime.InteropServices.UnmanagedType.ByValTStr, SizeConst = 128)] public string Adapter;
            public int Flags;
            [System.Runtime.InteropServices.MarshalAs(System.Runtime.InteropServices.UnmanagedType.ByValTStr, SizeConst = 128)] public string Id;
            [System.Runtime.InteropServices.MarshalAs(System.Runtime.InteropServices.UnmanagedType.ByValTStr, SizeConst = 128)] public string Key;
        }
        [System.Runtime.InteropServices.DllImport("user32.dll", CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
        static extern bool EnumDisplayDevices(string device, int index, ref DisplayDevice d, int flags);

        public static bool IsVirtual(Screen s)
        {
            var d = new DisplayDevice(); d.Size = System.Runtime.InteropServices.Marshal.SizeOf(typeof(DisplayDevice));
            for (int i = 0; EnumDisplayDevices(null, i, ref d, 0); i++)
                if (d.Name == s.DeviceName) return d.Adapter.IndexOf("Virtual Display", StringComparison.OrdinalIgnoreCase) >= 0;
            return false;
        }

        [System.Runtime.InteropServices.DllImport("dxgi.dll")] static extern int CreateDXGIFactory1(ref Guid iid, out IntPtr factory);
        [System.Runtime.InteropServices.UnmanagedFunctionPointer(System.Runtime.InteropServices.CallingConvention.StdCall)] delegate int EnumFn(IntPtr self, int index, out IntPtr result);
        [System.Runtime.InteropServices.UnmanagedFunctionPointer(System.Runtime.InteropServices.CallingConvention.StdCall)] delegate int DescFn(IntPtr self, IntPtr desc);

        // Slot 7 is EnumAdapters on a factory, EnumOutputs on an adapter and GetDesc on an output.
        static T Slot7<T>(IntPtr com) where T : class
        {
            var table = System.Runtime.InteropServices.Marshal.ReadIntPtr(com);
            var fn = System.Runtime.InteropServices.Marshal.ReadIntPtr(table, 7 * IntPtr.Size);
            return System.Runtime.InteropServices.Marshal.GetDelegateForFunctionPointer(fn, typeof(T)) as T;
        }

        /// <summary>ddagrab's output_idx on the first graphics adapter, or -1.</summary>
        public static int CaptureIndex(string deviceName)
        {
            var iid = new Guid("770aae78-f26f-4dba-a829-253c83d1b387");
            IntPtr factory, adapter, output;
            if (CreateDXGIFactory1(ref iid, out factory) < 0) return -1;
            var desc = System.Runtime.InteropServices.Marshal.AllocHGlobal(256);
            try
            {
                if (Slot7<EnumFn>(factory)(factory, 0, out adapter) < 0) return -1;
                try
                {
                    for (int i = 0; Slot7<EnumFn>(adapter)(adapter, i, out output) >= 0; i++)
                    {
                        string name = null;
                        if (Slot7<DescFn>(output)(output, desc) >= 0) name = System.Runtime.InteropServices.Marshal.PtrToStringUni(desc);
                        System.Runtime.InteropServices.Marshal.Release(output);
                        if (name == deviceName) return i;
                    }
                    return -1;
                }
                finally { System.Runtime.InteropServices.Marshal.Release(adapter); }
            }
            finally { System.Runtime.InteropServices.Marshal.FreeHGlobal(desc); System.Runtime.InteropServices.Marshal.Release(factory); }
        }

        public static Screen FindVirtual() { foreach (var s in Screen.AllScreens) if (IsVirtual(s)) return s; return null; }

        public static string Label(Screen s, int number)
        {
            return (IsVirtual(s) ? "Virtuell" : "Bildschirm " + number) + "  (" + s.Bounds.Width + " x " + s.Bounds.Height + ")" + (s.Primary ? " Haupt" : "");
        }
    }

    class Window : Form
    {
        // Raise with every build that goes to the user; build.cmd puts it into the file name.
        public const string Version = "V.5";

        static readonly Color Back = Color.FromArgb(14, 18, 32), Card = Color.FromArgb(30, 34, 48), Accent = Color.FromArgb(79, 140, 255);
        readonly TextBox host = new TextBox(), code = new TextBox();
        readonly ComboBox quality = new ComboBox(), screen = new ComboBox(), mode = new ComboBox();
        readonly Button connect = new Button();
        readonly Label status = new Label();
        readonly NotifyIcon tray = new NotifyIcon();
        Sender sender;

        public Window()
        {
            Text = "PeakTV Cast " + Version; BackColor = Back; ForeColor = Color.White;
            Font = new Font("Segoe UI", 10f); AutoScaleMode = AutoScaleMode.Dpi;
            ClientSize = new Size(420, 420); FormBorderStyle = FormBorderStyle.FixedSingle; MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            var title = new Label { Text = "PeakTV Cast " + Version, Font = new Font("Segoe UI", 20f, FontStyle.Bold), Location = new Point(20, 12), AutoSize = true };
            Controls.Add(title);
            var config = Config.Load();
            host.Text = Config.Get(config, "host", "");
            Row("Box-Adresse", host, 70);
            Row("Code (nur beim 1. Mal)", code, 110);
            code.MaxLength = 7;
            mode.Items.Add("Spiegeln"); mode.Items.Add("Erweitern");
            Row("Modus", mode, 150);
            Row("Bildschirm", screen, 190);
            mode.SelectedIndex = Config.Get(config, "mode", "") == "extend" ? 1 : 0;
            mode.SelectedIndexChanged += delegate { FillScreens(); SaveMode(); };
            FillScreens();
            quality.Items.Add(new Quality("Scharf (1080p, 45)", 45, "1920:1080"));
            quality.Items.Add(new Quality("Viel Bewegung (1080p, 30)", 30, "1920:1080"));
            quality.Items.Add(new Quality("Schnell (720p, 45)", 45, "1280:720"));
            quality.SelectedIndex = 0;
            Row("Qualität", quality, 230);
            connect.Text = "Verbinden"; connect.SetBounds(20, 285, 380, 48);
            connect.FlatStyle = FlatStyle.Flat; connect.BackColor = Accent; connect.FlatAppearance.BorderSize = 0;
            connect.Font = new Font("Segoe UI", 13f, FontStyle.Bold);
            connect.Click += delegate { Toggle(); };
            Controls.Add(connect);
            status.SetBounds(20, 345, 380, 65); status.Text = "Nicht verbunden.";
            Controls.Add(status);
            AcceptButton = connect;

            tray.Icon = SystemIcons.Application; tray.Text = "PeakTV Cast"; tray.Visible = true;
            var menu = new ContextMenuStrip();
            menu.Items.Add("Öffnen", null, delegate { Restore(); });
            menu.Items.Add("Verbinden / Trennen", null, delegate { Toggle(); });
            menu.Items.Add("Beenden", null, delegate { Close(); });
            tray.ContextMenuStrip = menu;
            tray.DoubleClick += delegate { Restore(); };
            Resize += delegate { if (WindowState == FormWindowState.Minimized) Hide(); };
            FormClosed += delegate { if (sender != null) sender.Stop(); tray.Visible = false; tray.Dispose(); };
        }

        void Row(string label, Control c, int y)
        {
            Controls.Add(new Label { Text = label, Location = new Point(20, y + 4), Size = new Size(165, 24) });
            c.SetBounds(190, y, 210, 28); c.BackColor = Card; c.ForeColor = Color.White;
            var box = c as ComboBox; if (box != null) { box.DropDownStyle = ComboBoxStyle.DropDownList; box.FlatStyle = FlatStyle.Flat; }
            Controls.Add(c);
        }

        readonly List<Screen> shown = new List<Screen>();

        /// <summary>Spiegeln: the real screens to choose from. Erweitern: only the virtual one.</summary>
        void FillScreens()
        {
            bool extend = mode.SelectedIndex == 1;
            var before = screen.SelectedIndex >= 0 && screen.SelectedIndex < shown.Count ? shown[screen.SelectedIndex].DeviceName : "";
            screen.Items.Clear(); shown.Clear();
            int number = 0, select = 0;
            foreach (var s in Screen.AllScreens)
            {
                number++;
                if (Displays.IsVirtual(s) != extend) continue;
                if (s.DeviceName == before || (before.Length == 0 && s.Primary)) select = shown.Count;
                shown.Add(s); screen.Items.Add(Displays.Label(s, number));
            }
            if (shown.Count > 0) screen.SelectedIndex = select;
            screen.Enabled = !extend && shown.Count > 0;
            if (sender == null) status.Text = extend ? ExtendHint() : "Nicht verbunden.";
        }

        string ExtendHint()
        {
            if (shown.Count == 0) return "Kein virtueller Bildschirm gefunden. Ist der Treiber installiert und mit Win+P \"Erweitern\" gewählt?";
            var b = shown[0].Bounds;
            return b.Width == 1920 && b.Height == 1080 ? "Bereit zum Erweitern."
                : "Tipp: Den virtuellen Bildschirm in den Windows-Anzeigeeinstellungen auf 1920 x 1080 stellen (jetzt " + b.Width + " x " + b.Height + ").";
        }

        void SaveMode()
        {
            var config = Config.Load(); config["mode"] = mode.SelectedIndex == 1 ? "extend" : "mirror"; Config.Save(config);
        }

        /// <summary>--toggle, --erweitern, --spiegeln, --trennen (also sent by a second start, e.g. from Droid Deck).</summary>
        public void Command(string command)
        {
            if (command == "--zeigen") { Restore(); return; }
            if (command == "--trennen") { after = null; if (sender != null) Toggle(); return; }
            if (command == "--toggle") { after = null; Toggle(); return; }
            if (command != "--erweitern" && command != "--spiegeln") return;
            int wanted = command == "--erweitern" ? 1 : 0;
            if (sender != null)
            {
                if (mode.SelectedIndex == wanted) return;
                after = command; Toggle(); return; // disconnect first, then connect in the other mode
            }
            mode.SelectedIndex = wanted;
            Toggle();
            if (sender == null) Notify(status.Text);
        }

        string after;

        /// <summary>The box needs a moment to free the old connection.</summary>
        static void Later(int milliseconds, MethodInvoker action)
        {
            var timer = new System.Windows.Forms.Timer { Interval = milliseconds };
            timer.Tick += delegate { timer.Stop(); timer.Dispose(); action(); };
            timer.Start();
        }

        void Notify(string text) { tray.ShowBalloonTip(4000, "PeakTV Cast", text.Length > 0 ? text : "Nicht möglich", ToolTipIcon.Info); }

        /// <summary>Started by a command: stay next to the clock, no window in the way.</summary>
        public void StartHidden(string command)
        {
            ShowInTaskbar = false; WindowState = FormWindowState.Minimized;
            Shown += delegate { Hide(); ShowInTaskbar = true; Command(command); };
        }

        void Restore() { Show(); WindowState = FormWindowState.Normal; Activate(); }

        void Toggle()
        {
            if (sender != null) { sender.Stop(); connect.Enabled = false; return; }
            FillScreens(); // screens may have changed since the window was opened
            if (shown.Count == 0) return;
            var target = shown[screen.SelectedIndex];
            int index = Displays.CaptureIndex(target.DeviceName);
            if (index < 0) { status.Text = "Diesen Bildschirm kann die Grafikkarte nicht aufnehmen."; return; }
            var s = new Sender();
            sender = s;
            s.Status += delegate (string t) { Ui(delegate { status.Text = t; tray.Text = "PeakTV Cast: verbunden"; }); };
            s.Ended += delegate (string t)
            {
                Ui(delegate { if (sender != s) return; sender = null; FillScreens(); status.Text = t; connect.Text = "Verbinden"; connect.Enabled = true; mode.Enabled = true;
                    if (after != null) { var next = after; after = null; Later(1500, delegate { Command(next); }); }
                    else if (!Visible && t != "Getrennt") Notify(t); tray.Text = "PeakTV Cast"; });
            };
            connect.Text = "Trennen";
            var entered = code.Text.Replace(" ", ""); code.Text = "";
            s.Start(host.Text.Trim(), entered, (Quality)quality.SelectedItem, index);
            mode.Enabled = false; screen.Enabled = false;
        }

        void Ui(MethodInvoker action) { try { if (!IsDisposed) BeginInvoke(action); } catch (InvalidOperationException) { } }
    }

    static class Program
    {
        [System.Runtime.InteropServices.DllImport("user32.dll")] static extern bool SetProcessDPIAware();

        [STAThread]
        static int Main(string[] args)
        {
            SetProcessDPIAware();
            // Test mode without window: PeakTVCast.exe --run <seconds> <logfile> [code]
            // --screens <logfile>: how the program sees the screens.
            if (args.Length >= 2 && args[0] == "--screens")
            {
                var lines = new List<string>(); int number = 0;
                foreach (var s in Screen.AllScreens) lines.Add(s.DeviceName + "  " + Displays.Label(s, ++number) + "  output_idx=" + Displays.CaptureIndex(s.DeviceName));
                File.WriteAllLines(args[1], lines.ToArray()); return 0;
            }
            if (args.Length >= 3 && args[0] == "--run") return Headless(int.Parse(args[1]), args[2], args.Length > 3 ? args[3] : "");
            var command = args.Length > 0 ? args[0].ToLowerInvariant() : "";
            if (command.Length > 0 && command != "--toggle" && command != "--erweitern" && command != "--spiegeln" && command != "--trennen") command = "";
            bool first;
            using (var mutex = new Mutex(true, @"Local\PeakTVCast-Window", out first))
            {
                if (!first) { Send(command.Length > 0 ? command : "--zeigen"); return 0; }
                if (command == "--trennen") return 0; // nothing is running, nothing to disconnect
                Application.EnableVisualStyles();
                var window = new Window();
                if (command.Length > 0) window.StartHidden(command);
                Listen(window);
                Application.Run(window);
                GC.KeepAlive(mutex);
            }
            return 0;
        }

        const string PipeName = "PeakTVCast-Befehle";

        static void Send(string command)
        {
            try
            {
                using (var pipe = new System.IO.Pipes.NamedPipeClientStream(".", PipeName, System.IO.Pipes.PipeDirection.Out))
                {
                    pipe.Connect(3000);
                    var bytes = Encoding.ASCII.GetBytes(command + "\n");
                    pipe.Write(bytes, 0, bytes.Length);
                }
            }
            catch (Exception) { MessageBox.Show("PeakTV Cast läuft schon, antwortet aber nicht. Bitte beenden und neu starten.", "PeakTV Cast"); }
        }

        static void Listen(Window window)
        {
            var t = new Thread(delegate ()
            {
                while (true)
                {
                    try
                    {
                        using (var pipe = new System.IO.Pipes.NamedPipeServerStream(PipeName, System.IO.Pipes.PipeDirection.In, 1))
                        {
                            pipe.WaitForConnection();
                            var line = new StreamReader(pipe).ReadLine();
                            if (line != null && !window.IsDisposed) window.BeginInvoke((MethodInvoker)delegate { window.Command(line); });
                        }
                    }
                    catch (Exception) { Thread.Sleep(500); }
                }
            });
            t.IsBackground = true;
            window.HandleCreated += delegate { if (!t.IsAlive) t.Start(); };
        }

        static int Headless(int seconds, string log, string code)
        {
            var done = new ManualResetEvent(false);
            var s = new Sender();
            File.WriteAllText(log, "");
            s.Status += delegate (string t) { File.AppendAllText(log, t + Environment.NewLine); };
            s.Ended += delegate (string t) { File.AppendAllText(log, "ENDE: " + t + Environment.NewLine); done.Set(); };
            var config = Config.Load();
            s.Start(Config.Get(config, "host", ""), code, new Quality("Test", 45, "1920:1080"), Environment.GetEnvironmentVariable("PEAKCAST_EXTEND") == "1" && Displays.FindVirtual() != null ? Displays.CaptureIndex(Displays.FindVirtual().DeviceName) : 0);
            if (!done.WaitOne(seconds * 1000)) { s.Stop(); done.WaitOne(3000); }
            return 0;
        }
    }
}
