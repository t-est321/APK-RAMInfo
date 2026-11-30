package com.dlna.memory;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import java.io.IOException;
import java.io.RandomAccessFile;
public final class MainActivity extends Activity implements MemoryFetcher.Callback {
  private ActivityManager activityManager;
  private RootView rootView;
  private MemoryFetcher fetcher;
  private MemFormatter formatter;
  private final int[] lastI = {-1, -1};
  private final long[] lastL = {-1, -1};
  private long appMaxMb = 0;
  private long totalMb = 0;
  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
    formatter = new MemFormatter();
    ActivityManager.MemoryInfo tmpInfo = new ActivityManager.MemoryInfo();
    if (activityManager != null) {
      activityManager.getMemoryInfo(tmpInfo);
    }
    totalMb = tmpInfo.totalMem >> 20;
    long threshMb = tmpInfo.threshold >> 20;
    appMaxMb = Runtime.getRuntime().maxMemory() >> 20;
    StringBuilder sb = new StringBuilder(128);
    sb.append("Low RAM threshold: ");
    sb.append(threshMb);
    sb.append(" MB  |  Low RAM device: ");
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && activityManager != null) {
      sb.append(activityManager.isLowRamDevice() ? "Yes :(" : "No");
    } else {
      sb.append("Unknown");
    }
    String thresh = sb.toString();
    sb.setLength(0);
    sb.append("\n\n\n[ Device Info ]\nName: ");
    sb.append(Build.MODEL);
    sb.append("\nVersion: ");
    sb.append(Build.VERSION.RELEASE);
    sb.append("\nManufacturer: ");
    sb.append(Build.MANUFACTURER);
    String info = sb.toString();
    rootView = new RootView(this, new StaticTexts(thresh, info));
    setContentView(rootView);
  }
  @Override
  protected void onResume() {
    super.onResume();
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    lastI[0] = lastI[1] = -1;
    lastL[0] = lastL[1] = -1;
    fetcher = new MemoryFetcher(activityManager);
    fetcher.start(this);
  }
  @Override
  protected void onPause() {
    super.onPause();
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (fetcher != null) {
      fetcher.stop();
      fetcher = null;
    }
  }
  @Override
  public void onResult(long availMem, long appUsedKbRaw, boolean lowMemory) {
    if (availMem == lastL[1] && appUsedKbRaw == lastL[0]) {
      return;
    }
    long freeKb = availMem >> 10;
    long freeMb = freeKb >> 10;
    long usedMb = totalMb - freeMb;
    long appUsedKb = appUsedKbRaw / 2;
    int pct = (totalMb > 0) ? (int) (usedMb * 100 / totalMb) : 0;
    int color = ColorHelper.get(pct);
    if (availMem != lastL[1]) {
      lastL[1] = availMem;
      if (pct != lastI[0]) {
        lastI[0] = pct;
        MemFormatter.FormatResult memRes = formatter.formatMem(totalMb, usedMb, freeMb);
        rootView.setBuf(0, memRes.buf, memRes.len);
        MemFormatter.FormatResult barRes = formatter.formatBar(pct);
        rootView.setBuf(1, barRes.buf, barRes.len);
      }
      int statusIdx = MemFormatter.statusIndex(pct, lowMemory);
      if (statusIdx != lastI[1]) {
        lastI[1] = statusIdx;
        rootView.setBuf(3, StaticTexts.STATUS[statusIdx], StaticTexts.STATUS[statusIdx].length);
      }
    }
    if (appUsedKbRaw != lastL[0]) {
      lastL[0] = appUsedKbRaw;
      MemFormatter.FormatResult detRes = formatter.formatDetails(usedMb, freeMb,
        (totalMb << 10) - freeKb, freeKb, appUsedKb >> 10, appUsedKb, appMaxMb);
      rootView.setBuf(2, detRes.buf, detRes.len);
    }
    rootView.setDynColor(color);
    rootView.refresh();
  }
}
final class ColorHelper {
  static int get(int pct) {
    int r, g;
    if (pct <= 39) {
      r = 0;
      g = 255;
    } else if (pct <= 67) {
      r = (pct - 39) * 255 / 28;
      g = 255;
    } else if (pct <= 90) {
      r = 255;
      g = (90 - pct) * 255 / 23;
    } else {
      r = 255;
      g = 0;
    }
    if (r > 255) r = 255;
    if (r < 0) r = 0;
    if (g > 255) g = 255;
    if (g < 0) g = 0;
    return (255 << 24) | (r << 16) | (g << 8) | 32;
  }
  private ColorHelper() {}
}
final class StaticTexts {
  static final char[] HEADER = "RAM MONITOR".toCharArray();
  static final String[] PARTS = {
    "Total: ",
    " MB\nUsed:  ",
    " MB\nFree:  ",
    " MB",
    "\nUsed: ",
    " GB  |  Free: ",
    " GB\nUsed: ",
    " KB | Free: ",
    " KB\nApp RAM: ",
    " MB (",
    " KB) | Max: ",
    " MB\n\n"
  };
  static final int S_TOTAL = 0;
  static final int S_USED_MB = 1;
  static final int S_FREE_MB = 2;
  static final int S_MB = 3;
  static final int S_USED_N = 4;
  static final int S_GB_FREE = 5;
  static final int S_GB_USED = 6;
  static final int S_KB_FREE = 7;
  static final int S_KB_APP = 8;
  static final int S_MB_KB = 9;
  static final int S_KB_MAX = 10;
  static final int S_MB_END = 11;
  static final char[][] STATUS;
  static {
    String[] statusStrings = {
      "\u25cf EXCELLENT status\n",
      "\u25cf OPTIMAL status\n",
      "\u25cf PERFECT status\n",
      "\u25cf VERY GOOD status\n",
      "\u25cf GOOD status\n",
      "\u25cf NORMAL usage\n",
      "\u25cf MILD usage\n",
      "\u25cf MODERATE usage\n",
      "\u25cf ABOVE AVERAGE usage\n",
      "\u25cf HIGH usage\n",
      "\u25cf VERY HIGH usage\n",
      "\u26a0 EXTREMELY HIGH usage\n",
      "\u26a0 CRITICAL - Low memory!\n"
    };
    int count = statusStrings.length;
    STATUS = new char[count][];
    for (int i = 0; i < count; i++) {
      STATUS[i] = statusStrings[i].toCharArray();
    }
  }
  final char[] threshChars;
  final char[] infoChars;
  StaticTexts(String thresh, String info) {
    int tl = thresh.length();
    threshChars = new char[tl];
    thresh.getChars(0, tl, threshChars, 0);
    int il = info.length();
    infoChars = new char[il];
    info.getChars(0, il, infoChars, 0);
  }
}
final class MemFormatter {
  private final FormatResult[] res = {
    new FormatResult(new char[64]),
    new FormatResult(new char[28]),
    new FormatResult(new char[160])
  };
  static int statusIndex(int pct, boolean lowMemory) {
    if (lowMemory || pct >= 95) return 12;
    if (pct < 40) return 0;
    return (pct - 40) / 5 + 1;
  }
  FormatResult formatMem(long totalMb, long usedMb, long freeMb) {
    FormatResult r = res[0];
    char[] buf = r.buf;
    int idx = 0;
    idx = appendStr(StaticTexts.S_TOTAL, buf, idx);
    idx = longToChars(totalMb, buf, idx);
    idx = appendStr(StaticTexts.S_USED_MB, buf, idx);
    idx = longToChars(usedMb, buf, idx);
    idx = appendStr(StaticTexts.S_FREE_MB, buf, idx);
    idx = longToChars(freeMb, buf, idx);
    idx = appendStr(StaticTexts.S_MB, buf, idx);
    r.len = idx;
    return r;
  }
  FormatResult formatBar(int pct) {
    FormatResult r = res[1];
    char[] buf = r.buf;
    int filled = pct * 20 / 100;
    int idx = 0;
    buf[idx++] = '[';
    for (int i = 0; i < 20; i++) {
      buf[idx++] = i < filled ? '\u2588' : '\u2591';
    }
    buf[idx++] = ']';
    buf[idx++] = ' ';
    idx = longToChars(pct, buf, idx);
    buf[idx++] = '%';
    r.len = idx;
    return r;
  }
  FormatResult formatDetails(long usedMb, long freeMb, long usedKb, long freeKb,
      long appUsedMb, long appUsedKb, long appMaxMb) {
    FormatResult r = res[2];
    char[] buf = r.buf;
    int idx = 0;
    idx = appendStr(StaticTexts.S_USED_N, buf, idx);
    idx = appendGb(usedMb, buf, idx);
    idx = appendStr(StaticTexts.S_GB_FREE, buf, idx);
    idx = appendGb(freeMb, buf, idx);
    idx = appendStr(StaticTexts.S_GB_USED, buf, idx);
    idx = longToChars(usedKb, buf, idx);
    idx = appendStr(StaticTexts.S_KB_FREE, buf, idx);
    idx = longToChars(freeKb, buf, idx);
    idx = appendStr(StaticTexts.S_KB_APP, buf, idx);
    idx = longToChars(appUsedMb, buf, idx);
    idx = appendStr(StaticTexts.S_MB_KB, buf, idx);
    idx = longToChars(appUsedKb, buf, idx);
    idx = appendStr(StaticTexts.S_KB_MAX, buf, idx);
    idx = longToChars(appMaxMb, buf, idx);
    idx = appendStr(StaticTexts.S_MB_END, buf, idx);
    r.len = idx;
    return r;
  }
  private static int appendStr(int strIdx, char[] dst, int offset) {
    String s = StaticTexts.PARTS[strIdx];
    int len = s.length();
    s.getChars(0, len, dst, offset);
    return offset + len;
  }
  private static int appendGb(long mb, char[] buf, int offset) {
    long whole = mb / 1024;
    long frac = ((mb * 100) / 1024) % 100;
    offset = longToChars(whole, buf, offset);
    buf[offset++] = '.';
    if (frac < 10) {
      buf[offset++] = '0';
    }
    offset = longToChars(frac, buf, offset);
    return offset;
  }
  private static int longToChars(long value, char[] buf, int offset) {
    if (value == 0) {
      buf[offset] = '0';
      return offset + 1;
    }
    int len = 0;
    long temp = value;
    while (temp > 0) {
      len++;
      temp /= 10;
    }
    int pos = offset + len;
    temp = value;
    while (temp > 0) {
      pos--;
      buf[pos] = (char) ('0' + (temp % 10));
      temp /= 10;
    }
    return offset + len;
  }
  static final class FormatResult {
    final char[] buf;
    int len;
    FormatResult(char[] buf) {
      this.buf = buf;
    }
  }
}
final class RootView extends View {
  private static final int PAD = 48;
  private static final char[] EMPTY = new char[0];
  private static final Typeface TYPEFACE_BOLD =
    Typeface.create(Typeface.DEFAULT, Typeface.BOLD);
  private final Paint[] paints = new Paint[7];
  private final float[] lines = new float[7];
  private final float[] tops = new float[7];
  private final char[][] bufs = {EMPTY, EMPTY, EMPTY, EMPTY};
  private final int[] lens = new int[4];
  private float cx;
  private int dynColor = Color.GREEN;
  private boolean dirty = false;
  private final StaticTexts staticTexts;
  RootView(Context context, StaticTexts texts) {
    super(context);
    this.staticTexts = texts;
    setBackgroundColor(Color.BLACK);
    float dp = context.getResources().getDisplayMetrics().density;
    float[] sizes = {22, 20, 16, 14, 17, 12, 12};
    int[] colors = {Color.WHITE, Color.GREEN, Color.GREEN, Color.GRAY,
      Color.GREEN, Color.rgb(230, 230, 230), Color.DKGRAY};
    Paint.FontMetrics fm = new Paint.FontMetrics();
    for (int i = 0; i < 7; i++) {
      paints[i] = makePaint(sizes[i] * dp, colors[i], i == 2, i < 2);
      paints[i].getFontMetrics(fm);
      lines[i] = fm.bottom - fm.top + fm.leading;
      tops[i] = -fm.top;
    }
  }
  private static Paint makePaint(float size, int color, boolean mono, boolean bold) {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setTextSize(size);
    p.setColor(color);
    p.setTextAlign(Paint.Align.CENTER);
    if (mono) {
      p.setTypeface(Typeface.MONOSPACE);
    } else if (bold) {
      p.setTypeface(TYPEFACE_BOLD);
    }
    return p;
  }
  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    cx = w / 2f;
  }
  void setDynColor(int color) {
    if (dynColor == color) {
      return;
    }
    dynColor = color;
    paints[1].setColor(color);
    paints[2].setColor(color);
    paints[4].setColor(color);
    dirty = true;
  }
  void setBuf(int idx, char[] buf, int len) {
    bufs[idx] = buf;
    lens[idx] = len;
    dirty = true;
  }
  void refresh() {
    if (dirty) {
      invalidate();
    }
  }
  @Override
  protected void onDraw(Canvas canvas) {
    dirty = false;
    float y = PAD + tops[0];
    canvas.drawText(StaticTexts.HEADER, 0, StaticTexts.HEADER.length, cx, y, paints[0]);
    y += lines[0];
    y = drawLines(canvas, bufs[0], lens[0], y, 1);
    y += 8;
    y = drawLines(canvas, bufs[1], lens[1], y, 2);
    y += 4;
    y = drawLines(canvas, bufs[2], lens[2], y, 3);
    y += 4;
    y = drawLines(canvas, bufs[3], lens[3], y, 4);
    y += PAD;
    y = drawLines(canvas, staticTexts.threshChars, staticTexts.threshChars.length, y, 6);
    y += 8;
    drawLines(canvas, staticTexts.infoChars, staticTexts.infoChars.length, y, 5);
  }
  private float drawLines(Canvas canvas, char[] buf, int len, float y, int style) {
    float line = lines[style];
    Paint paint = paints[style];
    y += tops[style];
    int start = 0;
    for (int i = 0; i < len; i++) {
      if (buf[i] == '\n') {
        if (i > start) {
          canvas.drawText(buf, start, i - start, cx, y, paint);
        }
        y += line;
        start = i + 1;
      }
    }
    if (start < len) {
      canvas.drawText(buf, start, len - start, cx, y, paint);
      y += line;
    }
    return y - tops[style];
  }
}
final class MemoryFetcher {
  interface Callback {
    void onResult(long availMem, long appUsedKb, boolean lowMemory);
  }
  private static final long INTERVAL_MS = 90L;
  private final ActivityManager am;
  private final ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
  private final Handler mainHandler = new Handler(Looper.getMainLooper());
  private HandlerThread thread;
  private Handler bgHandler;
  private Callback callback;
  private volatile boolean running = false;
  private long lastAvail;
  private long lastAppKb;
  private boolean lastLow;
  private final byte[] readBuf = new byte[1024];
  private RandomAccessFile procFile;
  MemoryFetcher(ActivityManager am) {
    this.am = am;
  }
  void start(Callback cb) {
    if (running) {
      return;
    }
    callback = cb;
    thread = new HandlerThread("mem-fetcher");
    thread.setPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
    thread.start();
    bgHandler = new Handler(thread.getLooper());
    try {
      procFile = new RandomAccessFile("/proc/self/status", "r");
    } catch (IOException e) {
      procFile = null;
    }
    running = true;
    bgHandler.post(fetchTask);
  }
  void stop() {
    running = false;
    if (bgHandler != null) {
      bgHandler.removeCallbacksAndMessages(null);
      bgHandler = null;
    }
    mainHandler.removeCallbacksAndMessages(null);
    if (thread != null) {
      thread.quit();
      thread = null;
    }
    if (procFile != null) {
      try {
        procFile.close();
      } catch (IOException ignored) {}
      procFile = null;
    }
    callback = null;
  }
  private long readVmRssKb() {
    if (procFile == null) {
      return 0L;
    }
    try {
      procFile.seek(0L);
      int total = 0;
      int read;
      while ((read = procFile.read(readBuf, total, readBuf.length - total)) > 0) {
        total += read;
        if (total >= readBuf.length) {
          break;
        }
      }
      if (total <= 0) {
        return 0L;
      }
      int i = 0;
      while (i < total) {
        if (i + 5 < total
            && readBuf[i] == 'V'
            && readBuf[i + 1] == 'm'
            && readBuf[i + 2] == 'R'
            && readBuf[i + 3] == 'S'
            && readBuf[i + 4] == 'S'
            && readBuf[i + 5] == ':') {
          i += 6;
          while (i < total && (readBuf[i] == ' ' || readBuf[i] == '\t')) {
            i++;
          }
          long val = 0L;
          while (i < total && readBuf[i] >= '0' && readBuf[i] <= '9') {
            val = val * 10 + (readBuf[i] - '0');
            i++;
          }
          return val;
        }
        while (i < total && readBuf[i] != '\n') {
          i++;
        }
        i++;
      }
      return 0L;
    } catch (IOException e) {
      return 0L;
    }
  }
  private final Runnable fetchTask = new Runnable() {
    @Override
    public void run() {
      if (!running) {
        return;
      }
      if (am != null) {
        am.getMemoryInfo(info);
      }
      lastAvail = info.availMem;
      lastLow = info.lowMemory;
      lastAppKb = readVmRssKb();
      mainHandler.post(deliverTask);
      if (running && bgHandler != null) {
        bgHandler.postDelayed(fetchTask, INTERVAL_MS);
      }
    }
  };
  private final Runnable deliverTask = new Runnable() {
    @Override
    public void run() {
      if (!running || callback == null) {
        return;
      }
      callback.onResult(lastAvail, lastAppKb, lastLow);
    }
  };
}