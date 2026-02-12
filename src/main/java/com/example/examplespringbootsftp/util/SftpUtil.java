package com.example.examplespringbootsftp.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.future.ConnectFuture;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.config.keys.FilePasswordProvider;
import org.apache.sshd.common.keyprovider.FileKeyPairProvider;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * SFTPユーティリティクラス
 * SFTP（SSH File Transfer Protocol）接続を管理し、ファイル操作を提供します。
 */
@Slf4j
public class SftpUtil implements AutoCloseable {

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String privateKeyPath;
    private final String passphrase;
    private final int timeout;

    private SshClient client;
    private ClientSession session;
    private SftpClient sftp;

    /**
     * SftpUtilのコンストラクタ（パスワード認証）
     *
     * @param host ホスト名
     * @param port ポート番号
     * @param username ユーザー名
     * @param password パスワード
     * @param timeout タイムアウト（ミリ秒）
     */
    public SftpUtil(String host, int port, String username, String password, int timeout) {
        this(host, port, username, password, null, null, timeout);
    }

    /**
     * SftpUtilのコンストラクタ（公開鍵認証）
     *
     * @param host ホスト名
     * @param port ポート番号
     * @param username ユーザー名
     * @param privateKeyPath 秘密鍵ファイルパス
     * @param passphrase パスフレーズ（必要な場合）
     * @param timeout タイムアウト（ミリ秒）
     */
    public SftpUtil(String host, int port, String username, String password, String privateKeyPath, String passphrase, int timeout) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.privateKeyPath = privateKeyPath;
        this.passphrase = passphrase;
        this.timeout = timeout;
    }

    /**
     * SFTP接続を確立します
     *
     * @throws FileTransferException 接続失敗時
     */
    public void connect() {
        try {
            log.info("SFTP接続を開始します: {}:{}", host, port);
            
            client = SshClient.setUpDefaultClient();
            client.start();

            ConnectFuture future = client.connect(username, host, port);
            session = future.verify(timeout).getSession();

            // 秘密鍵認証
            if (privateKeyPath != null && !privateKeyPath.isBlank()) {
                log.debug("秘密鍵認証を使用します: {}", privateKeyPath);
                Path keyPath = Paths.get(privateKeyPath);
                FileKeyPairProvider keyPairProvider = new FileKeyPairProvider(keyPath);
                
                if (passphrase != null && !passphrase.isBlank()) {
                    keyPairProvider.setPasswordFinder(FilePasswordProvider.of(passphrase));
                }
                
                session.setKeyIdentityProvider(keyPairProvider);
            }

            // パスワード認証
            if (password != null && !password.isBlank()) {
                log.debug("パスワード認証を使用します");
                session.addPasswordIdentity(password);
            }

            session.auth().verify(timeout);
            sftp = SftpClientFactory.instance().createSftpClient(session);
            
            log.info("SFTP接続が正常に確立されました");
        } catch (Exception e) {
            log.error("SFTP接続に失敗しました", e);
            throw new FileTransferException("SFTP接続に失敗しました", e);
        }
    }

    /**
     * SFTP接続を切断します
     */
    public void disconnect() {
        try {
            if (sftp != null) {
                sftp.close();
                log.debug("SftpClientをクローズしました");
            }
            if (session != null) {
                session.close();
                log.debug("ClientSessionをクローズしました");
            }
            if (client != null) {
                client.stop();
                log.debug("SshClientを停止しました");
            }
            log.info("SFTP接続を切断しました");
        } catch (Exception e) {
            log.warn("SFTP接続の切断中にエラーが発生しました", e);
        }
    }

    /**
     * 接続状態を確認します
     *
     * @return 接続中の場合true
     */
    public boolean isConnected() {
        return session != null && session.isOpen() && sftp != null;
    }

    /**
     * ファイルをアップロードします
     *
     * @param localFilePath ローカルファイルパス
     * @param remoteFilePath リモートファイルパス
     * @throws FileTransferException アップロード失敗時
     */
    public void uploadFile(String localFilePath, String remoteFilePath) {
        try (InputStream is = Files.newInputStream(Paths.get(localFilePath));
             OutputStream os = sftp.write(remoteFilePath)) {
            
            log.info("ファイルアップロード開始: {} -> {}", localFilePath, remoteFilePath);
            is.transferTo(os);
            log.info("ファイルアップロード完了: {}", remoteFilePath);
        } catch (Exception e) {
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
        try (InputStream is = sftp.read(remoteFilePath)) {
            log.info("ファイルダウンロード開始: {} -> {}", remoteFilePath, localFilePath);
            Path localPath = Paths.get(localFilePath);
            Files.copy(is, localPath, StandardCopyOption.REPLACE_EXISTING);
            log.info("ファイルダウンロード完了: {}", localFilePath);
        } catch (Exception e) {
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
        try {
            log.info("ファイル一覧取得: {}", remoteDirectory);
            
            List<String> result = new ArrayList<>();
            Iterable<SftpClient.DirEntry> entries = sftp.readDir(remoteDirectory);
            
            for (SftpClient.DirEntry entry : entries) {
                String fileName = entry.getFilename();
                // "." と ".." を除外
                if (!".".equals(fileName) && !"..".equals(fileName)) {
                    result.add(fileName);
                }
            }
            
            log.debug("取得したファイル数: {}", result.size());
            return result;
        } catch (Exception e) {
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
        try {
            log.info("ファイル削除: {}", remoteFilePath);
            sftp.remove(remoteFilePath);
            log.info("ファイル削除完了: {}", remoteFilePath);
        } catch (Exception e) {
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
        try {
            log.debug("ファイル存在確認: {}", remoteFilePath);
            
            SftpClient.Attributes attrs = sftp.stat(remoteFilePath);
            boolean exists = attrs != null && !attrs.isDirectory();
            
            log.debug("ファイル存在確認結果: {} = {}", remoteFilePath, exists);
            return exists;
        } catch (IOException e) {
            // ファイルが存在しない場合はIOExceptionがスローされる
            log.debug("ファイルが存在しません: {}", remoteFilePath);
            return false;
        } catch (Exception e) {
            log.error("ファイル存在確認に失敗しました", e);
            throw new FileTransferException("ファイル存在確認に失敗しました: " + remoteFilePath, e);
        }
    }

    @Override
    public void close() {
        disconnect();
    }
}
