# 推送到 GitHub

本机当前状态：**没有配 remote，没装 gh 命令行，没有 SSH 密钥**。
下面三种方案任选一种，命令都可以直接复制执行。

---

## 前置：先在 GitHub 建一个空仓库

打开 https://github.com/new

- Repository name：`library-system`
- 可见性：公开或私有都行
- **不要勾** Add a README / .gitignore / license —— 本地已经有内容了，勾了会产生冲突

建完页面上会显示仓库地址，形如：
`https://github.com/你的用户名/library-system.git`

---

## 方案 A：HTTPS + 访问令牌（推荐，最通用）

### 1. 生成令牌

GitHub → 右上角头像 → Settings → Developer settings →
Personal access tokens → **Tokens (classic)** → Generate new token (classic)

- Note：`library-system-push`
- Expiration：30 天就够
- 勾选权限：**`repo`**（整个大类，推送私有库也需要）

生成后那串 `ghp_xxxxxxxx` **只显示一次**，先复制到安全的地方。

### 2. 添加 remote 并推送

```bash
cd "/Users/chenshenghao/Doubao/chats/2026-12-01/new-chat/library-system"

git remote add origin https://github.com/你的用户名/library-system.git
git branch -M main
git push -u origin main
```

推送时会提示输入账号密码：

- Username：你的 GitHub 用户名
- Password：**粘贴刚才那串 token**，不是登录密码

macOS 会把凭据存进钥匙串，下次不用再输。

> 想免交互直接推，可以把 token 写进 URL（**token 会明文留在 `.git/config` 里，公共电脑别这么干**）：
> ```bash
> git remote set-url origin https://你的用户名:ghp_你的token@github.com/你的用户名/library-system.git
> ```

---

## 方案 B：SSH 密钥

### 1. 生成密钥

```bash
ssh-keygen -t ed25519 -C "2166145464@qq.com" -f ~/.ssh/id_ed25519 -N ""
```

一路回车（`-N ""` 表示不设密码，图省事；想更安全可以设一个）。

### 2. 把公钥贴到 GitHub

```bash
pbcopy < ~/.ssh/id_ed25519.pub   # 已复制到剪贴板
```

打开 https://github.com/settings/keys → **New SSH key** → 粘贴 → Add SSH key

### 3. 验证并推送

```bash
ssh -T git@github.com          # 出现 "Hi 用户名! You've successfully authenticated" 即可

cd "/Users/chenshenghao/Doubao/chats/2026-12-01/new-chat/library-system"
git remote add origin git@github.com:你的用户名/library-system.git
git branch -M main
git push -u origin main
```

---

## 方案 C：装 GitHub CLI，网页点一次授权

```bash
brew install gh
gh auth login          # 选 GitHub.com → HTTPS → Login with a web browser，粘一次性验证码
gh repo create library-system --public --source=. --remote=origin --push
```

最后一条命令会自动建仓库、配 remote、推送，一步到位。

---

## 常见报错

| 现象 | 原因与处理 |
|---|---|
| `remote origin already exists` | 已经有 remote 了，改用 `git remote set-url origin <新地址>` |
| `failed to push some refs` / `rejected` | 远程仓库不是空的（建仓库时勾了 README）。执行 `git pull --rebase origin main` 合并后再推 |
| `Support for password authentication was removed` | 你输的是 GitHub 登录密码。必须用 token（方案 A）或 SSH（方案 B） |
| `Permission denied (publickey)` | SSH 公钥没加到 GitHub，或加错了账号。用 `ssh -T git@github.com` 先验证 |
| `host key verification failed` | 第一次连 GitHub，输入 `yes` 接受指纹即可 |

---

## 推送前已经处理好的事

- `application.yml` 里的数据库口令和 JWT 密钥已改成 `${环境变量:默认值}` 写法，
  本地不配环境变量照样能跑（默认值生效），线上用 `DB_PASSWORD`、`JWT_SECRET` 覆盖即可
- `.gitignore` 已排除 `target/`、`.idea/`、`*.iml` 等，仓库只有 64 个源文件、不到 2 MB
- 13+ 次语义化提交，历史干净，没有把密码、密钥提交进去过
