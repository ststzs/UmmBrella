package ba.kisobran.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Daje samo sliku koju je korisnik podijelio, i pokretne slike sistemu, za obavjestenja. */
public class Shared extends ContentProvider {
    static final Uri PICTURE = Uri.parse("content://ba.kisobran.app.share/umbrella.png");

    static File file(Context c) { return new File(new File(c.getCacheDir(), "share"), "umbrella.png"); }

    static File notices(Context c) { return new File(c.getFilesDir(), "notices"); }

    static Uri notice(File f) { return Uri.parse("content://ba.kisobran.app.share/notices/" + f.getName()); }

    /** Samo fajl iz te jedne fascikle; null za sve drugo. */
    private File notice(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null || !name.matches("[0-9a-f]+-[0-9]+\\.webp")) return null;
        File f = new File(notices(getContext()), name);
        return notice(f).equals(uri) ? f : null;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = PICTURE.equals(uri) ? file(getContext()) : notice(uri);
        if (f == null || !mode.equals("r")) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        MatrixCursor m = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        if (PICTURE.equals(uri)) m.addRow(new Object[]{"UmmBrella.png", file(getContext()).length()});
        return m;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return PICTURE.equals(uri) ? "image/png" : "image/webp"; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String where, String[] args) { return 0; }
}
