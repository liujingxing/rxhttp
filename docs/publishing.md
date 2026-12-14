<!--
- Author: liujingxing
- Date: 2026-12-11 18:35:43 (UTC+08:00)
- AI Tool: OpenAI Codex
- AI Model: `GPT-6.3 Astra`
-->

# RxHttp 首次发布到 Maven Central

RxHttp 4.x 的发布坐标是 `io.github.liujingxing:rxhttp:<版本>`。发布包含 KMP 根元数据、Android、JVM、iOS arm64 真机和 Apple Silicon 模拟器，以及注解和编译器。推送版本 tag 后，GitHub Actions 在 macOS 构建机上完成编译、签名、消费验证和上传。 [工作流配置](../.github/workflows/publish.yml)

第一次发布先完成第 1～3 步。以后发布新版本从第 4 步开始，Token 和签名密钥过期时更新对应的 Secrets。4.x 在 `ktor/develop` 上维护，`master` 用于维护 3.x。

## 1. 开通命名空间并生成发布 Token

1. 打开 Central Portal，用 GitHub 的 `liujingxing` 账号登录。
2. 从右上角账号菜单进入 **View Namespaces**，确认 `io.github.liujingxing` 的状态为 **Verified**。使用 GitHub 注册时通常会自动开通该命名空间。如果页面给出了 **Verification Key**，按 Portal 的指引在同一 GitHub 账号下创建指定名称的临时公开仓库，完成验证后即可删除。GitHub 登录后始终找不到自动开通的命名空间时，可联系 Sonatype Central Support。 [Central Portal](https://central.sonatype.com/) · [命名空间验证](https://central.sonatype.org/register/namespace/#github-namespaces)
3. 打开 **User Token** 页面，点 **Generate User Token**。输入一个便于识别的名称，例如 `RxHttp GitHub Actions`，并选择有效期。
4. 记录弹窗生成的 **Username** 和 **Password**，分别用于 `CENTRAL_USERNAME` 和 `CENTRAL_PASSWORD`。弹窗关闭后只能重新生成，建议直接存入 GitHub Secrets 或密码管理器。 [生成 User Token](https://central.sonatype.com/usertoken) · [Token 说明](https://central.sonatype.org/publish/generate-portal-token/)

## 2. 生成 GPG 签名密钥并上传公钥

在终端运行 `gpg --version` 检查是否已安装 GnuPG。macOS 上如果使用 Homebrew，可以通过 `brew install gnupg` 安装。生成一把用于 RxHttp 发布的主签名密钥，把示例邮箱换成愿意公开的邮箱，并按提示设置私钥口令。密钥的用户标识会随公钥发布。 [GnuPG 下载](https://gnupg.org/download/) · [GnuPG 密钥管理](https://gnupg.org/documentation/manuals/gnupg/OpenPGP-Key-Management.html)

```sh
gpg --quick-generate-key 'RxHttp Release Signing <release@example.com>' rsa3072 sign 2y
gpg --list-secret-keys --fingerprint
```

找到签名密钥的完整指纹，复制到下面的变量中。通过 HTTPS 接口上传公钥，Central 用它验证发布包签名。上传后用指纹末尾 16 位查询服务器，并核对返回的完整指纹。 [Central 的签名和密钥服务器要求](https://central.sonatype.org/publish/requirements/gpg/#distributing-your-public-key)

```sh
fingerprint='替换为上一步显示的完整指纹'
gpg --armor --export "$fingerprint" |
  curl -fsS --data-urlencode 'keytext@-' https://keyserver.ubuntu.com/pks/add

key_id=$(printf '%s' "$fingerprint" | tail -c 16)
curl -fsS "https://keyserver.ubuntu.com/pks/lookup?op=index&options=mr&search=0x${key_id}" |
  grep -Fi "pub:${fingerprint}:"
```

## 3. 在 GitHub 配置四个 Secrets

打开 `liujingxing/rxhttp` 的 **Settings → Secrets and variables → Actions → Secrets**，分别点 **New repository secret** 添加以下四项。 [GitHub 仓库设置](https://github.com/liujingxing/rxhttp/settings/secrets/actions) · [配置 GitHub Actions Secrets](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets#creating-secrets-for-a-repository)

| Secret 名称 | 填入的值 |
| --- | --- |
| `CENTRAL_USERNAME` | 第 1 步生成的 Token **Username** |
| `CENTRAL_PASSWORD` | 同一枚 Token 的 **Password** |
| `SIGNING_KEY` | 第 2 步的 ASCII 装甲 GPG 私钥全文，包括头尾标记和换行 |
| `SIGNING_PASSWORD` | 生成 GPG 密钥时设置的私钥口令 |

macOS 上可以把私钥直接复制到剪贴板，然后粘贴到 `SIGNING_KEY` 的 **Secret** 输入框。保存后用 `printf '' | pbcopy` 清空剪贴板。

```sh
gpg --armor --export-secret-keys "$fingerprint" | pbcopy
```

如果已经登录 GitHub CLI，可以直接从管道设置 `SIGNING_KEY`。Token、私钥和口令保存在 GitHub Secrets 或密码管理器中，避免写入仓库文件或终端日志。 [GitHub CLI 的 `gh secret set`](https://cli.github.com/manual/gh_secret_set)

```sh
gpg --armor --export-secret-keys "$fingerprint" | gh secret set SIGNING_KEY --repo liujingxing/rxhttp
```

## 4. 从 `ktor/develop` 推送版本 tag

切换到 `ktor/develop`，确认待发布源码和工作流都已经提交，然后把分支推到 GitHub。工作流会核对版本 tag 所指提交是否在远端 `ktor/develop` 的历史中。 [GitHub tag 推送事件](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#push)

```sh
git switch ktor/develop
git status --short
git log -1 --oneline
git push origin ktor/develop
```

从已确认的提交打 tag。推送 tag 会自动开始发布，`v4.0.0` 对应 Maven 版本 `4.0.0`，`v4.0.0-rc.1` 对应 `4.0.0-rc.1`。同一个 Maven 版本只发布一次。 [Central 的版本不可变规则](https://central.sonatype.org/publish/requirements/immutability/)

```sh
git tag -a v4.0.0 -m 'Release RxHttp 4.0.0'
git push origin refs/tags/v4.0.0
```

### 触发已推送的版本 tag

GitHub 从触发事件所指向的提交读取工作流。以早于这个工作流的 `v1.0.0-beta1` 为例，在最新的 `origin/ktor/develop` 上创建并推送 `publish/v1.0.0-beta1`。这个 tag 负责启动新工作流，工作流检出原 `v1.0.0-beta1` 的源码，发布 Maven 版本 `1.0.0-beta1`。 [GitHub 工作流触发规则](https://docs.github.com/en/actions/concepts/workflows-and-actions/workflows#workflow-triggers)

```sh
git fetch origin ktor/develop
git tag publish/v1.0.0-beta1 origin/ktor/develop
git push origin refs/tags/publish/v1.0.0-beta1
```

如果发布在上传前失败，且修复涉及工作流本身，从修复后的提交创建新的触发 tag，例如 `publish/retry-1/v1.0.0-beta1`。最后一段仍指向原版本 tag，Maven 版本仍为 `1.0.0-beta1`。

## 5. 查看运行记录并确认部署结果

1. 推送 tag 后，在仓库的 **Actions** 页面查看 **Publish to Maven Central**。如果当前地址是 `/actions/new`，回到 `/actions` 查看运行记录。 [RxHttp Actions](https://github.com/liujingxing/rxhttp/actions)
2. **Build and sign all publications** 会在 macOS 上生成签名包。**Test the staged Maven artifacts** 会用独立消费工程验证仓库中的平台产物。
3. **Publish the bundle** 会上传同一份签名包。Central Portal 自动校验并发布。Actions 的 **Summary** 写入 Deployment ID，日志会显示部署状态。等到 `PUBLISHED` 再进入下一步。 [Central Portal 部署列表](https://central.sonatype.com/publishing/deployments) · [部署状态说明](https://central.sonatype.org/publish/publish-portal-api/#verify-status-of-the-deployment)

| 遇到的问题 | 从哪里查起 |
| --- | --- |
| 推送 tag 后没有工作流 | 检查此次推送是否新建了远端 tag，以及 tag 指向的提交是否包含支持 tag 推送的工作流。 |
| 工作流拒绝发布提交 | 确认 `ktor/develop` 已推送，并包含 tag 指向的提交。使用 `publish/` 时，原版本 tag 也需要指向该分支历史中的提交。 |
| 签名步骤失败 | 检查 `SIGNING_KEY` 是否包含完整头尾及换行，并确认 `SIGNING_PASSWORD` 对应同一把密钥。 |
| Central 上传返回 `401` 或 `403` | 检查 Token 是否过期、两个 Secret 是否来自同一枚 Token，以及 Portal 账号的命名空间是否已验证。 |
| Central 显示 `FAILED` | 查看 Deployment 的校验错误。公钥查不到时，用签名指纹检查密钥服务器。版本已存在时，发布修复需要新版本。 |
| Actions 轮询超时 | 用 Summary 里的 Deployment ID 到 Portal 查已有部署。如果正在校验或发布，先等待该部署完成。 |

## 6. 验证 Maven Central 上的各平台产物

Portal 显示 `PUBLISHED` 后，用实际发布的版本执行下面的检查。每个地址都应返回成功状态。这样可以分别确认 KMP 元数据、Android AAR、JVM JAR 和两个 iOS `.klib` 可下载。 [Central 发布状态](https://central.sonatype.org/publish/publish-portal-api/#verify-status-of-the-deployment)

```sh
(
    set -e
    version=4.0.0
    base=https://repo.maven.apache.org/maven2/io/github/liujingxing
    for entry in rxhttp:module rxhttp-android:aar rxhttp-jvm:jar \
        rxhttp-iosarm64:klib rxhttp-iossimulatorarm64:klib rxhttp-compiler:jar; do
        artifact=${entry%:*}
        extension=${entry#*:}
        curl -fsSI -o /dev/null -w '%{http_code} %{url_effective}\n' \
            "$base/$artifact/$version/$artifact-$version.$extension"
    done
)
```

最后，从一个独立的消费工程使用 `mavenCentral()` 解析 `io.github.liujingxing:rxhttp:<版本>` 和同版本的 `rxhttp-compiler`，编译使用到的目标。若 Gradle 曾缓存查找失败，可用 `--refresh-dependencies` 再构建一次。纯 Maven JVM 使用 `rxhttp-jvm`。 [Gradle 接入](../README_zh.md#41添加依赖) · [Maven JVM 接入](../maven_dependency.md)

## 在本地预先生成签名包

这一步可选。有 Xcode、JDK 17 和 Android SDK 37 的 macOS 环境可以先在本机生成发布包。设置 `ANDROID_HOME` 后，在刚才配置了 `fingerprint` 的终端中执行以下命令。口令通过终端提示读入，命令结束后退出子 shell。

```sh
(
    signing_key=$(gpg --armor --export-secret-keys "$fingerprint") || exit 1
    export ORG_GRADLE_PROJECT_signingInMemoryKey="$signing_key"
    printf 'GPG 私钥口令: '
    read -r -s ORG_GRADLE_PROJECT_signingInMemoryKeyPassword
    printf '\n'
    export ORG_GRADLE_PROJECT_signingInMemoryKeyPassword
    ./gradlew --no-configuration-cache centralBundle -PcentralRelease -Pversion=4.0.0
)
```

产物是 `build/distributions/rxhttp-4.0.0-central.zip`。如果选择手动发布，可把生成的 ZIP 上传到 Central Portal，校验通过后点 **Publish**。同一个版本选择 Actions 工作流或手动上传其中一种流程。 [Central Portal 手动上传](https://central.sonatype.org/publish/publish-portal-upload/)
