package com.example.examplespringbootsftp.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPSClient;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * FTPSユーティリティクラス
 * FTPS（FTP over SSL/TLS）接続を管理し、ファイル操作を提供します。
 */
@Slf4j
public class FtpsUtil implements AutoCloseable {

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final int timeout;
    private final boolean passiveMode;

    private FTPSClient ftpsClient;

    /**
     * FTPSUtilのコンストラクタ
     *
     * @param host ホスト名
     * @param port ポート番号
     * @param username ユーザー名
     * @param password パスワード
     * @param timeout タイムアウト（ミリ秒）
     * @param passiveMode パッシブモード（true）またはアクティブモード（false）
     */
    public FtpsUtil(String host, int port, String username, String password, int timeout, boolean passiveMode) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.timeout = timeout;
        this.passiveMode = passiveMode;
    }

    /**
     * FTPS接続を確立します
     *
     * @throws FileTransferException 接続失敗時
     */
    public void connect() {
        try {
            log.info("FTPS接続を開始します: {}:{}", host, port);
            ftpsClient = new FTPSClient();
            ftpsClient.setConnectTimeout(timeout);
            ftpsClient.setDefaultTimeout(timeout);
            ftpsClient.setDataTimeout(timeout);

            ftpsClient.connect(host, port);
            log.debug("サーバーへの接続が確立されました");

            if (!ftpsClient.login(username, password)) {
                throw new FileTransferException("FTPSログインに失敗しました");
            }
            log.debug("ログインに成功しました: {}", username);

            ftpsClient.setFileType(FTP.BINARY_FILE_TYPE);
            ftpsClient.execPBSZ(0);
            ftpsClient.execPROT("P");

            if (passiveMode) {
                ftpsClient.enterLocalPassiveMode();
                log.debug("パッシブモードに設定しました");
            } else {
                ftpsClient.enterLocalActiveMode();
                log.debug("アクティブモードに設定しました");
            }

            log.info("FTPS接続が正常に確立されました");
        } catch (IOException e) {
            log.error("FTPS接続に失敗しました", e);
            throw new FileTransferException("FTPS接続に失敗しました", e);
        }
    }

    /**
     * FTPS接続を切断します
     */
    public void disconnect() {
        if (ftpsClient != null && ftpsClient.isConnected()) {
            try {
                ftpsClient.logout();
                ftpsClient.disconnect();
                log.info("FTPS接続を切断しました");
            } catch (IOException e) {
                log.warn("FTPS接続の切断中にエラーが発生しました", e);
            }
        }
    }

    /**
     * 接続状態を確認します
     *
     * @return 接続中の場合true
     */
    public boolean isConnected() {
        return ftpsClient != null && ftpsClient.isConnected();
    }

    /**
     * ファイルをアップロードします
     *
     * @param localFilePath ローカルファイルパス
     * @param remoteFilePath リモートファイルパス
     * @throws FileTransferException アップロード失敗時
     */
    public void uploadFile(String localFilePath, String remoteFilePath) {
        if (!isConnected()) {
            throw new FileTransferException("FTPS接続が確立されていません");
        }
        
        try (FileInputStream fis = new FileInputStream(localFilePath)) {
            log.info("ファイルアップロード開始: {} -> {}", localFilePath, remoteFilePath);
            
            boolean success = ftpsClient.storeFile(remoteFilePath, fis);
            if (!success) {
                throw new FileTransferException("ファイルアップロードに失敗しました: " + remoteFilePath);
            }
            
            log.info("ファイルアップロード完了: {}", remoteFilePath);
        } catch (IOException e) {
            log.error("ファイルアップロードに失敗しました", e);
            throw new FileTransferException("ファイルアップロードに失敗しました: " + localFilePath, e);
        }
    }

    /**
     * ファイルをダウンロードします
     *
     * @param remoteFilePath リモートファイルパス
     * @param localFilePath ローカルファイルパス
     * @throws FileTransferException ダウンロード失敗時
     */
    public void downloadFile(String remoteFilePath, String localFilePath) {
        if (!isConnected()) {
            throw new FileTransferException("FTPS接続が確立されていません");
        }
        
        try (FileOutputStream fos = new FileOutputStream(localFilePath)) {
            log.info("ファイルダウンロード開始: {} -> {}", remoteFilePath, localFilePath);
            
            boolean success = ftpsClient.retrieveFile(remoteFilePath, fos);
            if (!success) {
                throw new FileTransferException("ファイルダウンロードに失敗しました: " + remoteFilePath);
            }
            
            log.info("ファイルダウンロード完了: {}", localFilePath);
        } catch (IOException e) {
            log.error("ファイルダウンロードに失敗しました", e);
            throw new FileTransferException("ファイルダウンロードに失敗しました: " + remoteFilePath, e);
        }
    }

    /**
     * 指定ディレクトリのファイル一覧を取得します
     *
     * @param remoteDirectory リモートディレクトリパス
     * @return ファイル名のリスト
     * @throws FileTransferException ファイル一覧取得失敗時
     */
    public List<String> listFiles(String remoteDirectory) {
        if (!isConnected()) {
            throw new FileTransferException("FTPS接続が確立されていません");
        }
        
        try {
            log.info("ファイル一覧取得: {}", remoteDirectory);
            
            FTPFile[] files = ftpsClient.listFiles(remoteDirectory);
            List<String> fileNames = Arrays.stream(files)
                    .filter(file -> !file.isDirectory())
                    .map(FTPFile::getName)
                    .collect(Collectors.toList());
            
            log.debug("取得したファイル数: {}", fileNames.size());
            return fileNames;
        } catch (IOException e) {
            log.error("ファイル一覧の取得に失敗しました", e);
            throw new FileTransferException("ファイル一覧の取得に失敗しました: " + remoteDirectory, e);
        }
    }

    /**
     * ファイルを削除します
     *
     * @param remoteFilePath リモートファイルパス
     * @throws FileTransferException ファイル削除失敗時
     */
    public void deleteFile(String remoteFilePath) {
        if (!isConnected()) {
            throw new FileTransferException("FTPS接続が確立されていません");
        }
        
        try {
            log.info("ファイル削除: {}", remoteFilePath);
            
            boolean success = ftpsClient.deleteFile(remoteFilePath);
            if (!success) {
                throw new FileTransferException("ファイル削除に失敗しました: " + remoteFilePath);
            }
            
            log.info("ファイル削除完了: {}", remoteFilePath);
        } catch (IOException e) {
            log.error("ファイル削除に失敗しました", e);
            throw new FileTransferException("ファイル削除に失敗しました: " + remoteFilePath, e);
        }
    }

    /**
     * ファイルが存在するか確認します
     *
     * @param remoteFilePath リモートファイルパス
     * @return ファイルが存在する場合true
     * @throws FileTransferException 確認失敗時
     */
    public boolean fileExists(String remoteFilePath) {
        if (!isConnected()) {
            throw new FileTransferException("FTPS接続が確立されていません");
        }
        
        try {
            log.debug("ファイル存在確認: {}", remoteFilePath);
            
            // ファイルの親ディレクトリとファイル名を分割
            int lastSeparator = remoteFilePath.lastIndexOf('/');
            String directory = lastSeparator > 0 ? remoteFilePath.substring(0, lastSeparator) : "/";
            String fileName = remoteFilePath.substring(lastSeparator + 1);
            
            FTPFile[] files = ftpsClient.listFiles(directory);
            boolean exists = Arrays.stream(files)
                    .anyMatch(file -> file.getName().equals(fileName) && !file.isDirectory());
            
            log.debug("ファイル存在確認結果: {} = {}", remoteFilePath, exists);
            return exists;
        } catch (IOException e) {
            log.error("ファイル存在確認に失敗しました", e);
            throw new FileTransferException("ファイル存在確認に失敗しました: " + remoteFilePath, e);
        }
    }

    @Override
    public void close() {
        disconnect();
    }
}
