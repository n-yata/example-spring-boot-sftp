package com.example.demo;

import java.nio.file.Path;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class SftpService {

    private final FileTransferClient fileTransferClient;

    public SftpService(FileTransferClient fileTransferClient) {
        this.fileTransferClient = fileTransferClient;
    }

    /**
     * ファイルをアップロードする
     */
    public void upload(Path localFile, String remotePath) {
        fileTransferClient.connect();
        try {
            fileTransferClient.upload(localFile, remotePath);
        } finally {
            fileTransferClient.disconnect();
        }
    }

    /**
     * ファイルをダウンロードする
     */
    public void download(String remotePath, Path localFile) {
        fileTransferClient.connect();
        try {
            fileTransferClient.download(remotePath, localFile);
        } finally {
            fileTransferClient.disconnect();
        }
    }

    /**
     * リモートディレクトリ一覧を取得する
     */
    public List<String> list(String remoteDir) {
        fileTransferClient.connect();
        try {
            return fileTransferClient.list(remoteDir);
        } finally {
            fileTransferClient.disconnect();
        }
    }
}
