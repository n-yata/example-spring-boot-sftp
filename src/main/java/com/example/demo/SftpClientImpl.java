package com.example.demo;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.future.ConnectFuture;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.config.keys.FilePasswordProvider;
import org.apache.sshd.common.keyprovider.FileKeyPairProvider;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;
import org.springframework.stereotype.Component;

@Component
public class SftpClientImpl implements FileTransferClient {

    private final SftpProperties props;

    private SshClient client;
    private ClientSession session;
    private SftpClient sftp;

    public SftpClientImpl(SftpProperties props) {
        this.props = props;
    }

    @Override
    public void connect() {
        try {
            client = SshClient.setUpDefaultClient();
            client.start();

            ConnectFuture future = client.connect(
                    props.getUsername(),
                    props.getHost(),
                    props.getPort());

            session = future.verify(props.getTimeout()).getSession();

            // --- 秘密鍵認証（パスフレーズ対応） ---
            if (props.getPrivateKey() != null && !props.getPrivateKey().isBlank()) {
                Path keyPath = Path.of(props.getPrivateKey());
                FileKeyPairProvider keyPairProvider = new FileKeyPairProvider(keyPath);
                keyPairProvider.setPasswordFinder(
                        FilePasswordProvider.of(props.getPassphrase()));

                session.setKeyIdentityProvider(keyPairProvider);
            }

            // --- パスワード認証（併用可） ---
            if (props.getPassword() != null && !props.getPassword().isBlank()) {
                session.addPasswordIdentity(props.getPassword());
            }

            session.auth().verify(props.getTimeout());
            sftp = SftpClientFactory.instance().createSftpClient(session);

        } catch (Exception e) {
            throw new IllegalStateException("SFTP接続失敗", e);
        }
    }

    @Override
    public void disconnect() {
        try {
            if (sftp != null) {
                sftp.close();
            }
            if (session != null) {
                session.close();
            }
            if (client != null) {
                client.close();
                client.stop();
            }
        } catch (Exception e) {
            // ログだけ出して握りつぶす設計でもOK
        }
    }

    @Override
    public void upload(Path localFile, String remotePath) {
        try (InputStream is = Files.newInputStream(localFile);
                OutputStream os = sftp.write(remotePath)) {

            is.transferTo(os);

        } catch (Exception e) {
            throw new IllegalStateException("SFTP upload失敗", e);
        }
    }

    @Override
    public void download(String remotePath, Path localFile) {
        try (InputStream is = sftp.read(remotePath)) {
            Files.copy(is, localFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            throw new IllegalStateException("SFTP download失敗", e);
        }
    }

    @Override
    public List<String> list(String remoteDir) {
        try {
            List<String> result = new ArrayList<>();

            Iterable<SftpClient.DirEntry> entries = sftp.readDir(remoteDir);
            for (SftpClient.DirEntry entry : entries) {
                result.add(entry.getFilename());
            }

            return result;

        } catch (Exception e) {
            throw new IllegalStateException("SFTP list失敗", e);
        }
    }
}
