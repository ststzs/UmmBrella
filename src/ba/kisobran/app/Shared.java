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

/** Daje drugoj aplikaciji samo jednu sliku, i to kad je korisnik sam podijeli. */
public class Shared extends ContentProvider {
    static final Uri PICTURE = Uri.parse("content://ba.kisobran.app.share/umbrella.png");

    static File file(Context c) { return new File(new File(c.getCacheDir(), "share"), "umbrella.png"); }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!PICTURE.equals(uri) || !mode.equals("r")) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        MatrixCursor m = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        if (PICTURE.equals(uri)) m.addRow(new Object[]{"UmmBrella.png", file(getContext()).length()});
        return m;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "image/png"; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String where, String[] args) { return 0; }
}
