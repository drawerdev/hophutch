// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Parses the JSON bodies of the prepare requests into plain values. */
public final class PrepareRequestParser {

    public static final class FileEntry {
        /** LocalSend file id; null for the PocketHop format. */
        public final String id;
        public final String name;
        public final long size;
        public final String mimeType;

        FileEntry(String id, String name, long size, String mimeType) {
            this.id = id;
            this.name = name;
            this.size = size;
            this.mimeType = mimeType;
        }
    }

    public static final class Result {
        public final String alias;
        public final List<FileEntry> files;

        Result(String alias, List<FileEntry> files) {
            this.alias = alias;
            this.files = Collections.unmodifiableList(files);
        }
    }

    private PrepareRequestParser() {
    }

    /** Body of /api/prepare. */
    public static Result parsePocketHop(String body) throws IOException {
        JsonMini.JsonObject obj = JsonMini.parseObject(body);
        String alias = obj.getString("alias", "Remote Device");
        List<FileEntry> files = new ArrayList<FileEntry>();
        Object filesVal = obj.get("files");
        if (filesVal != null) {
            if (!(filesVal instanceof List)) {
                throw new IllegalArgumentException("files must be an array");
            }
            List<?> arr = (List<?>) filesVal;
            for (int i = 0; i < arr.size(); i++) {
                JsonMini.JsonObject f = asObject(arr.get(i));
                if (f == null) {
                    throw new IllegalArgumentException("file entry must be an object");
                }
                files.add(new FileEntry(null,
                        FilenameSanitizer.sanitize(f.getString("name", "file")),
                        f.getLong("size", 0L),
                        f.getString("mimeType", "application/octet-stream")));
            }
        }
        return new Result(alias, files);
    }

    /** Body of /api/localsend/v2/prepare-upload. */
    public static Result parseLocalSend(String body) throws IOException {
        JsonMini.JsonObject obj = JsonMini.parseObject(body);
        JsonMini.JsonObject info = obj.getObject("info");
        String alias = info != null ? info.getString("alias", "LocalSend Peer") : "LocalSend Peer";
        List<FileEntry> files = new ArrayList<FileEntry>();
        Object filesVal = obj.get("files");
        if (filesVal != null) {
            JsonMini.JsonObject filesObj = asObject(filesVal);
            if (filesObj == null) {
                throw new IllegalArgumentException("files must be an object");
            }
            for (String fileId : filesObj.keySet()) {
                JsonMini.JsonObject f = asObject(filesObj.get(fileId));
                if (f == null) {
                    throw new IllegalArgumentException("file entry must be an object");
                }
                files.add(new FileEntry(fileId,
                        FilenameSanitizer.sanitize(f.getString("fileName", "file")),
                        f.getLong("size", 0L),
                        f.getString("fileType", "application/octet-stream")));
            }
        }
        return new Result(alias, files);
    }

    @SuppressWarnings("unchecked")
    private static JsonMini.JsonObject asObject(Object v) {
        if (v instanceof JsonMini.JsonObject) {
            return (JsonMini.JsonObject) v;
        }
        if (v instanceof Map) {
            return new JsonMini.JsonObject((Map<String, ?>) v);
        }
        return null;
    }
}
