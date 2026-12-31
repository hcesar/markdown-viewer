package app.mdviewer;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final int REQ_OPEN = 42;
    private WebView web;
    private TextView title;
    private String currentName = "";
    private String currentMd = null;
    private Uri currentBaseDir = null; // pasta do arquivo, p/ imagens locais relativas
    private int fontPct = 100;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        SharedPreferences prefs = getSharedPreferences("md", MODE_PRIVATE);
        fontPct = prefs.getInt("fontPct", 100);

        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int bg = dark ? 0xFF121212 : 0xFFFFFFFF;
        int fg = dark ? 0xFFE6E6E6 : 0xFF1A1A1A;
        int barBg = dark ? 0xFF1C1C1C : 0xFFF2F2F2;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // Barra superior: título + botões
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(barBg);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(8);
        bar.setPadding(dp(12), pad, pad, pad);

        title = new TextView(this);
        title.setText("Markdown");
        title.setTextColor(fg);
        title.setTextSize(16);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        bar.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(barButton("A−", fg, v -> setFont(fontPct - 10)));
        bar.addView(barButton("A+", fg, v -> setFont(fontPct + 10)));
        bar.addView(barButton("Abrir", fg, v -> pickFile()));
        root.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        web = new WebView(this);
        web.setBackgroundColor(bg);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(true);
        s.setLoadWithOverviewMode(false);
        s.setUseWideViewPort(false);
        s.setTextZoom(fontPct);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String scheme = u.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)
                        || "mailto".equals(scheme) || "tel".equals(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this,
                                "Nenhum app para abrir o link", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                return false;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                // Imagens locais relativas ao arquivo .md (content:// ou file://)
                Uri u = req.getUrl();
                if (currentBaseDir != null && "mdlocal".equals(u.getScheme())) {
                    try {
                        String rel = Uri.decode(u.getPath());
                        if (rel.startsWith("/")) rel = rel.substring(1);
                        Uri target = resolveSibling(currentBaseDir, rel);
                        if (target != null) {
                            InputStream in = openUri(target);
                            if (in != null) {
                                return new WebResourceResponse(mimeOf(rel), null, in);
                            }
                        }
                    } catch (Exception ignored) { }
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                return null;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // targetSdk 35+: edge-to-edge obrigatório; a barra não pode ficar
        // embaixo da status bar nem o conteúdo embaixo da barra de navegação.
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                v.setPadding(0, insets.getSystemWindowInsetTop(), 0,
                        insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
        setContentView(root);
        handleIntent(getIntent());
        if (currentMd == null) showWelcome();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private Button barButton(String label, int fg, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(fg);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        b.setOnClickListener(click);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void setFont(int pct) {
        fontPct = Math.max(60, Math.min(220, pct));
        web.getSettings().setTextZoom(fontPct);
        getSharedPreferences("md", MODE_PRIVATE).edit()
                .putInt("fontPct", fontPct).apply();
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/markdown", "text/x-markdown", "text/plain",
                "application/octet-stream"});
        try {
            startActivityForResult(i, REQ_OPEN);
        } catch (Exception e) {
            Toast.makeText(this, "Nenhum seletor de arquivos", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_OPEN && result == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            openDocument(u);
        }
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
            openDocument(intent.getData());
        } else if (Intent.ACTION_SEND.equals(action)) {
            Uri stream = Build.VERSION.SDK_INT >= 33
                    ? intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class)
                    : intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream != null) {
                openDocument(stream);
            } else {
                String text = intent.getStringExtra(Intent.EXTRA_TEXT);
                if (text != null) showMarkdown("Texto compartilhado", text, null);
            }
        }
    }

    private void openDocument(Uri uri) {
        try {
            InputStream in = openUri(uri);
            if (in == null) throw new Exception("sem leitura");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
            showMarkdown(displayName(uri), text, parentOf(uri));
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui ler o arquivo", Toast.LENGTH_LONG).show();
            if (currentMd == null) showWelcome();
        }
    }

    private InputStream openUri(Uri uri) throws Exception {
        if ("file".equals(uri.getScheme())) {
            return new FileInputStream(new File(uri.getPath()));
        }
        return getContentResolver().openInputStream(uri);
    }

    private String displayName(Uri uri) {
        if ("content".equals(uri.getScheme())) {
            try (Cursor c = getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    String name = c.getString(0);
                    if (name != null && !name.isEmpty()) return name;
                }
            } catch (Exception ignored) { }
        }
        String seg = uri.getLastPathSegment();
        return seg != null ? seg : "Markdown";
    }

    /** Pasta que contém o arquivo, para resolver imagens relativas. */
    private Uri parentOf(Uri uri) {
        if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
            File parent = new File(uri.getPath()).getParentFile();
            return parent != null ? Uri.fromFile(parent) : null;
        }
        if ("content".equals(uri.getScheme())) {
            // content://.../document/<id> — tenta o pai pelo id do documento
            try {
                String docId = android.provider.DocumentsContract.getDocumentId(uri);
                int slash = docId.lastIndexOf('/');
                if (slash > 0) {
                    String parentId = docId.substring(0, slash);
                    return android.provider.DocumentsContract.buildDocumentUri(
                            uri.getAuthority(), parentId);
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    private Uri resolveSibling(Uri baseDir, String rel) {
        if ("file".equals(baseDir.getScheme())) {
            File f = new File(baseDir.getPath(), rel);
            return Uri.fromFile(f);
        }
        try {
            String baseId = android.provider.DocumentsContract.getDocumentId(baseDir);
            String childId = baseId + "/" + rel;
            return android.provider.DocumentsContract.buildDocumentUri(
                    baseDir.getAuthority(), childId);
        } catch (Exception e) {
            return null;
        }
    }

    private String mimeOf(String name) {
        String lower = name.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".bmp")) return "image/bmp";
        return "application/octet-stream";
    }

    private void showWelcome() {
        showMarkdown("Markdown",
                "# Markdown\n\n"
                + "Visualizador de arquivos `.md`.\n\n"
                + "- Toque em **Abrir** para escolher um arquivo.\n"
                + "- Ou toque num arquivo `.md` em outro app e escolha **Markdown**.\n"
                + "- `A−` / `A+` ajustam o tamanho do texto; pinça também dá zoom.\n"
                + "- Tema claro/escuro acompanha o sistema.\n\n"
                + "Sem internet, sem conta, sem rastreamento.\n",
                null);
    }

    private void showMarkdown(String name, String md, Uri baseDir) {
        currentName = name;
        currentMd = md;
        currentBaseDir = baseDir;
        title.setText(name);
        String b64 = Base64.encodeToString(
                md.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        web.loadDataWithBaseURL("mdlocal:///",
                viewerHtml(b64), "text/html", "utf-8", null);
    }

    private String viewerHtml(String mdBase64) {
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
            + "<style>" + CSS + "</style></head><body>"
            + "<article id='doc'></article>"
            + "<script>var MD_B64='" + mdBase64 + "';</script>"
            + "<script>" + JS + "</script>"
            + "</body></html>";
    }

    // Cores por variáveis: o tema escuro só troca as variáveis (no fim do CSS,
    // para não ser sobrescrito pelas regras claras). Código inline rosa/magenta
    // sobre cinza claro no tema claro, equivalente claro sobre fundo escuro no escuro.
    private static final String CSS =
        ":root{color-scheme:light dark;"
        + "--bg:#fff;--fg:#1a1a1a;--muted:#555;--link:#1f6feb;"
        + "--code-bg:#f0f1f3;--code-fg:#c2255c;--pre-bg:#f6f8fa;--pre-fg:#24292e;"
        + "--border:#d8dce0;--th-bg:#f1f3f5;--row-alt:#f7f8f9;--quote-border:#c9ced4;"
        + "--accent:#c2255c;"
        + "--tok-k:#d73a49;--tok-s:#22863a;--tok-n:#005cc5;--tok-c:#6a737d}"
        + "*{box-sizing:border-box}"
        + "body{margin:0;padding:20px 18px 48px;font-family:sans-serif;"
        + "font-size:17px;line-height:1.6;color:var(--fg);background:var(--bg);"
        + "word-wrap:break-word;-webkit-text-size-adjust:100%}"
        + "a{color:var(--link);text-decoration:none}"
        + "h1,h2,h3,h4,h5,h6{line-height:1.3;margin:1.2em 0 .5em;color:var(--fg)}"
        + "h1{font-size:1.9em;border-bottom:1px solid var(--border);padding-bottom:.3em}"
        + "h2{font-size:1.55em;border-bottom:1px solid var(--border);padding-bottom:.3em}"
        + "h3{font-size:1.3em}h4{font-size:1.1em}"
        + "p{margin:.7em 0}ul,ol{margin:.7em 0;padding-left:1.6em}li{margin:.3em 0}"
        + "li.task{list-style:none;margin-left:-1.4em}"
        + "input[type=checkbox]{width:1.05em;height:1.05em;vertical-align:-.15em;"
        + "margin-right:.45em;accent-color:var(--accent)}"
        + "code{font-family:monospace;font-size:.88em;background:var(--code-bg);"
        + "color:var(--code-fg);padding:.15em .35em;border-radius:5px}"
        + "pre{background:var(--pre-bg);color:var(--pre-fg);padding:14px;"
        + "border-radius:10px;overflow-x:auto}"
        + "pre code{background:none;color:inherit;padding:0;font-size:.85em;line-height:1.5}"
        + "blockquote{margin:.8em 0;padding:.2em 1em;"
        + "border-left:4px solid var(--quote-border);color:var(--muted)}"
        + "table{border-collapse:collapse;margin:1em 0;display:block;overflow-x:auto;"
        + "color:var(--fg)}"
        + "th,td{border:1px solid var(--border);padding:7px 11px;text-align:left}"
        + "th{background:var(--th-bg)}tr:nth-child(even) td{background:var(--row-alt)}"
        + "img{max-width:100%;height:auto;border-radius:8px}"
        + "hr{border:none;border-top:1px solid var(--border);margin:1.6em 0}"
        + ".tok-k{color:var(--tok-k);font-weight:bold}.tok-s{color:var(--tok-s)}"
        + ".tok-n{color:var(--tok-n)}.tok-c{color:var(--tok-c);font-style:italic}"
        + "@media(prefers-color-scheme:dark){:root{"
        + "--bg:#121212;--fg:#e6e6e6;--muted:#b5b5b5;--link:#6cb6ff;"
        + "--code-bg:#2b2b31;--code-fg:#ff8fab;--pre-bg:#1e1e24;--pre-fg:#e6edf3;"
        + "--border:#3d3d44;--th-bg:#26262c;--row-alt:#1a1a1f;--quote-border:#4a4a52;"
        + "--accent:#ff8fab;"
        + "--tok-k:#ff7b72;--tok-s:#a5d6ff;--tok-n:#79c0ff;--tok-c:#9aa4ae}}";

    // Renderizador Markdown enxuto, sem dependências.
    private static final String JS =
        "function esc(s){return s.replace(/&/g,'&amp;').replace(/</g,'&lt;')"
        + ".replace(/>/g,'&gt;').replace(/\"/g,'&quot;')}"
        + "function highlight(code){"
        + "var out='',re=/(\\/\\/[^\\n]*|#[^\\n]*|\\/\\*[\\s\\S]*?\\*\\/)|(\"(?:[^\"\\\\]|\\\\.)*\"|'(?:[^'\\\\]|\\\\.)*'|`(?:[^`\\\\]|\\\\.)*`)|\\b(\\d+(?:\\.\\d+)?)\\b|\\b(function|return|if|else|for|while|var|let|const|class|new|import|from|export|def|print|public|private|static|void|int|float|double|bool|true|false|null|None|True|False|async|await|try|catch|throw|switch|case|break|continue|in|of|typeof|instanceof|this|self|fn|mut|impl|struct|enum|match|use|pub|package|func|go|defer|val|fun|object|extends|implements|interface|namespace|using|foreach|echo|then|fi|do|done|end|begin|module|require|include)\\b/g;"
        + "var last=0,m;"
        + "while((m=re.exec(code))!==null){"
        + "out+=esc(code.slice(last,m.index));"
        + "var cls=m[1]?'tok-c':m[2]?'tok-s':m[3]?'tok-n':'tok-k';"
        + "out+='<span class=\"'+cls+'\">'+esc(m[0])+'</span>';"
        + "last=m.index+m[0].length;}"
        + "out+=esc(code.slice(last));return out;}"
        + "function inline(s){"
        + "var codes=[];"
        + "s=s.replace(/`([^`]+)`/g,function(m,c){codes.push(c);"
        + "return '\\u0001'+(codes.length-1)+'\\u0001';});"
        + "s=esc(s);"
        + "s=s.replace(/!\\[([^\\]]*)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)/g,"
        + "function(m,alt,src){"
        + "if(!/^(https?:|data:|mdlocal:)/i.test(src))src='mdlocal:///'+src.replace(/^\\.\\//,'');"
        + "return '<img alt=\"'+alt+'\" src=\"'+src+'\">';});"
        + "s=s.replace(/\\[([^\\]]+)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)/g,"
        + "'<a href=\"$2\">$1</a>');"
        + "s=s.replace(/\\*\\*([^*]+)\\*\\*/g,'<strong>$1</strong>');"
        + "s=s.replace(/__([^_]+)__/g,'<strong>$1</strong>');"
        + "s=s.replace(/\\*([^*\\n]+)\\*/g,'<em>$1</em>');"
        + "s=s.replace(/(^|[^\\w])_([^_\\n]+)_/g,'$1<em>$2</em>');"
        + "s=s.replace(/~~([^~]+)~~/g,'<del>$1</del>');"
        + "s=s.replace(/(^|[\\s(])(https?:\\/\\/[^\\s<)]+)/g,'$1<a href=\"$2\">$2</a>');"
        + "s=s.replace(/\\u0001(\\d+)\\u0001/g,function(m,i){"
        + "return '<code>'+esc(codes[+i])+'</code>';});"
        + "return s;}"
        + "function cells(row){"
        + "row=row.trim().replace(/^\\|/,'').replace(/\\|$/,'');"
        + "return row.split('|').map(function(c){return c.trim();});}"
        + "function isSep(row){return /^\\s*\\|?[\\s:|-]+\\|?\\s*$/.test(row)&&row.indexOf('-')>=0;}"
        + "function render(md){"
        + "var lines=md.replace(/\\r\\n?/g,'\\n').split('\\n');"
        + "var html='',i=0;"
        + "while(i<lines.length){"
        + "var line=lines[i];"
        + "if(/^\\s*$/.test(line)){i++;continue;}"
        + "var fence=line.match(/^\\s*(```|~~~)\\s*([\\w+-]*)/);"
        + "if(fence){var buf=[];i++;"
        + "while(i<lines.length&&!/^\\s*(```|~~~)\\s*$/.test(lines[i])){buf.push(lines[i]);i++;}"
        + "i++;html+='<pre><code>'+highlight(buf.join('\\n'))+'</code></pre>';continue;}"
        + "var h=line.match(/^(#{1,6})\\s+(.*)$/);"
        + "if(h){var lvl=h[1].length;"
        + "html+='<h'+lvl+'>'+inline(h[2].replace(/\\s+#+\\s*$/,''))+'</h'+lvl+'>';i++;continue;}"
        + "if(/^\\s*([-*_])(\\s*\\1){2,}\\s*$/.test(line)){html+='<hr>';i++;continue;}"
        + "if(line.indexOf('|')>=0&&i+1<lines.length&&isSep(lines[i+1])){"
        + "var head=cells(line);i+=2;var rows=[];"
        + "while(i<lines.length&&lines[i].indexOf('|')>=0&&!/^\\s*$/.test(lines[i])){rows.push(cells(lines[i]));i++;}"
        + "html+='<table><thead><tr>'+head.map(function(c){return '<th>'+inline(c)+'</th>';}).join('')+'</tr></thead><tbody>'"
        + "+rows.map(function(r){return '<tr>'+r.map(function(c){return '<td>'+inline(c)+'</td>';}).join('')+'</tr>';}).join('')"
        + "+'</tbody></table>';continue;}"
        + "if(/^\\s*>/.test(line)){var q=[];"
        + "while(i<lines.length&&/^\\s*>/.test(lines[i])){q.push(lines[i].replace(/^\\s*>\\s?/,''));i++;}"
        + "html+='<blockquote>'+render(q.join('\\n'))+'</blockquote>';continue;}"
        + "if(/^\\s*[-*+]\\s+/.test(line)||/^\\s*\\d+[.)]\\s+/.test(line)){"
        + "var ordered=/^\\s*\\d+[.)]\\s+/.test(line);var items=[];"
        + "while(i<lines.length){"
        + "var li=lines[i].match(/^\\s*(?:[-*+]|\\d+[.)])\\s+(.*)$/);"
        + "if(li){items.push(li[1]);i++;}"
        + "else if(/^\\s{2,}\\S/.test(lines[i])&&items.length){"
        + "items[items.length-1]+=' '+lines[i].trim();i++;}"
        + "else break;}"
        + "var tag=ordered?'ol':'ul';"
        + "html+='<'+tag+'>'+items.map(function(it){"
        + "var task=it.match(/^\\[([ xX])\\]\\s+(.*)$/);"
        + "if(task){var done=task[1].toLowerCase()==='x';"
        + "return '<li class=\"task\"><input type=\"checkbox\" disabled'+(done?' checked':'')+'>'+inline(task[2])+'</li>';}"
        + "return '<li>'+inline(it)+'</li>';}).join('')+'</'+tag+'>';continue;}"
        + "if(i+1<lines.length&&/^=+\\s*$/.test(lines[i+1])){"
        + "html+='<h1>'+inline(line.trim())+'</h1>';i+=2;continue;}"
        + "if(i+1<lines.length&&/^-+\\s*$/.test(lines[i+1])&&line.trim()){"
        + "html+='<h2>'+inline(line.trim())+'</h2>';i+=2;continue;}"
        + "var para=[line.trim()];i++;"
        + "while(i<lines.length&&!/^\\s*$/.test(lines[i])"
        + "&&!/^#{1,6}\\s/.test(lines[i])&&!/^\\s*(```|~~~)/.test(lines[i])"
        + "&&!/^\\s*>/.test(lines[i])&&!/^\\s*[-*+]\\s+/.test(lines[i])"
        + "&&!/^\\s*\\d+[.)]\\s+/.test(lines[i])"
        + "&&!(lines[i].indexOf('|')>=0&&i+1<lines.length&&isSep(lines[i+1]))){"
        + "para.push(lines[i].trim());i++;}"
        + "html+='<p>'+para.map(inline).join('<br>')+'</p>';"
        + "}"
        + "return html;}"
        + "var md=decodeURIComponent(escape(atob(MD_B64)));"
        + "document.getElementById('doc').innerHTML=render(md);";
}
