# RxHttp 首次发布到 Maven Central

RxHttp 4.x 的发布坐标是 `io.github.liujingxing:rxhttp:<版本>`。一个 tag 对应一个 Maven 版本，包含 KMP 根元数据、Android、JVM、iOS arm64 真机和 Apple Silicon 模拟器，以及注解、编译器和可选转换器。发布工作流会在 GitHub 的 macOS 构建机上完成编译、签名、消费验证和上传。 [工作流配置](../.github/workflows/publish.yml)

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

找到 `RxHttp Release Signing` 下方的完整指纹，复制到下面的变量中。上传的是公钥，Central 用它验证发布包签名。第二条命令可确认密钥服务器可以返回该公钥。 [Central 的签名和密钥服务器要求](https://central.sonatype.org/publish/requirements/gpg/#distributing-your-public-key)

```sh
fingerprint='替换为上一步显示的完整指纹'
gpg --keyserver keyserver.ubuntu.com --send-keys "$fingerprint"
gpg --keyserver keyserver.ubuntu.com --recv-keys "$fingerprint"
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

## 4. 提交发布配置并创建 tag

先用 `git status --short` 查看本地变更，将准备发布的源码、Gradle 发布配置和 `.github/workflows/publish.yml` 一起提交。如果本地所有已跟踪的修改都属于这次发布，首次可按以下命令提交。先看暂存的文件清单，确认内容后再执行 `git commit`。

```sh
git status --short
git add -u
git add -- .github/workflows/publish.yml docs/publishing.md
git diff --cached --stat
git diff --cached --check
```

确认暂存内容后提交。

```sh
git commit -m 'Configure Maven Central publishing'
```

GitHub Release 使用 tag 所指向的提交及其工作流。下面以 4.x 分支 `ktor/develop`、第一版 `4.0.0` 为例，先确认当前分支和提交，再推送该分支。 [GitHub Release 触发事件](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#release)

```sh
git branch --show-current
git log -1 --oneline
git push -u origin ktor/develop
```

确认 GitHub 上的 4.x 分支包含此次发布提交后，从这个提交创建并推送 tag。

```sh
git tag -a v4.0.0 -m 'Release RxHttp 4.0.0'
git push origin v4.0.0
```

工作流从输入的 tag 取版本，`v4.0.0` 发布为 `4.0.0`，`v4.0.0-rc.1` 发布为 `4.0.0-rc.1`。同一个 Maven 版本只发布一次。 [Central 的版本不可变规则](https://central.sonatype.org/publish/requirements/immutability/)

## 5. 运行工作流并确认部署结果

1. 在 GitHub 打开 **Releases → Draft a new release**，在 **Choose a tag** 选第 4 步已推送的 tag，例如 `v4.0.0`。这个 tag 应指向 4.x 的发布提交。
2. 填写标题和发布说明，再点 **Publish release**。这一步会触发 **Publish to Maven Central**。要发布预览版本时，可在创建 GitHub Release 时标为 pre-release。 [GitHub Release 管理](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository) · [发布工作流](../.github/workflows/publish.yml)
3. **Build and sign all publications** 会在 macOS 上生成签名包。**Test the staged Maven artifacts** 会用独立消费工程验证仓库中的平台产物。
4. **Publish the bundle** 会上传同一份签名包。Central Portal 自动校验并发布。Actions 的 **Summary** 写入 Deployment ID，日志会显示部署状态。等到 `PUBLISHED` 再进入下一步。 [Central Portal 部署列表](https://central.sonatype.com/publishing/deployments) · [部署状态说明](https://central.sonatype.org/publish/publish-portal-api/#verify-status-of-the-deployment)

当发布工作流也存在于 GitHub 默认分支时，可以通过 **Actions → Publish to Maven Central → Run workflow** 输入已有的 4.x tag 手动启动。每个版本选择一种触发方式。 [GitHub 手动运行工作流](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow)

| 遇到的问题 | 从哪里查起 |
| --- | --- |
| 发布 GitHub Release 后没有工作流 | 检查 Release 是否已发布，以及 tag 是否指向包含发布工作流的 4.x 提交。 |
| Actions 找不到 **Run workflow** | 检查默认分支上的工作流文件和你的仓库写入权限。 |
| 工作流找不到 tag | 确认第 4 步已推送完整 tag，且输入包含正确的 `v` 前缀。 |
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
