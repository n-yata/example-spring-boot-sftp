package com.example.demo;

import java.nio.file.Path;
import java.util.List;

public interface FileTransferClient {

    void connect();

    void disconnect();

    void upload(Path localFile, String remotePath);

    void download(String remotePath, Path localFile);

    List<String> list(String remoteDir);
}
