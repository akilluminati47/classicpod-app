package com.akilluminati47.upod;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public final class VideoStore {
    public static ArrayList cache;
    public static String cacheUri;

    public static final class ByTitle implements Comparator {
        @Override
        public int compare(Object obj, Object obj2) {
            return ((String[]) obj)[0].compareToIgnoreCase(((String[]) obj2)[0]);
        }
    }

    private static boolean isVideo(String str, String str2) {
        int iLastIndexOf;
        if (str2 != null && str2.startsWith("video/")) {
            return true;
        }
        if (str == null || (iLastIndexOf = str.lastIndexOf(46)) < 0) {
            return false;
        }
        return ",mp4,mkv,webm,3gp,m4v,mov,avi,ts,".contains("," + str.substring(iLastIndexOf + 1).toLowerCase() + ",");
    }

    public static ArrayList scan(Context context, Uri uri) {
        ArrayList arrayList = new ArrayList();
        try {
            scanDir(context.getContentResolver(), uri, DocumentsContract.getTreeDocumentId(uri), arrayList, 0);
        } catch (Exception e) {
        }
        Collections.sort(arrayList, new ByTitle());
        cacheUri = uri.toString();
        cache = arrayList;
        return arrayList;
    }

    private static void scanDir(ContentResolver contentResolver, Uri uri, String str, ArrayList arrayList, int i) {
        Cursor cursorQuery;
        if (i <= 6 && (cursorQuery = contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(uri, str), new String[]{"document_id", "_display_name", "mime_type"}, null, null, null)) != null) {
            while (cursorQuery.moveToNext()) {
                String string = cursorQuery.getString(0);
                String string2 = cursorQuery.getString(1);
                String string3 = cursorQuery.getString(2);
                if (string != null) {
                    if ("vnd.android.document/directory".equals(string3)) {
                        scanDir(contentResolver, uri, string, arrayList, i + 1);
                    } else if (string2 != null && !string2.startsWith(".") && isVideo(string2, string3)) {
                        arrayList.add(new String[]{title(string2), DocumentsContract.buildDocumentUriUsingTree(uri, string).toString()});
                    }
                }
            }
            cursorQuery.close();
        }
    }

    private static String title(String str) {
        if (str == null) {
            return "Video";
        }
        int iLastIndexOf = str.lastIndexOf(46);
        return iLastIndexOf > 0 ? str.substring(0, iLastIndexOf) : str;
    }
}
