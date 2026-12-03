<h1 align="center">泠泠七弦</h1>
<p align="center"><b>一句话，七种腔调。</b></p>

泠泠七弦是一款会"换腔调"的 Android 输入法：你照常打字，它把你这句话换成 AI 娘的口吻说出来——意思一个字不改，味儿全换了。

> 本项目是开源输入法 [CyIME](https://github.com/Cyletix/CyIME) 的**非官方修改版**，与 CyIME / Xime 官方无关，也未获其背书。原版说明见 [README.CyIME.md](README.CyIME.md)。

## 下载

到 **[Releases](../../releases/latest)** 下载最新的 `LinglingQixian-*-arm64-v8a.apk`，在手机上点开安装。

- 要求 Android 9 及以上、64 位 ARM 手机（近几年的安卓手机基本都是）。
- 不是应用商店来源，安装时系统可能提示"允许安装未知应用"，点允许即可。
- Releases 里还有一段 2 分钟的配置与使用教程视频。

## 效果

原句：今天加班到十点，真的不想干了。

| AI 娘 | 改写（DeepSeek 实测输出，未手改） |
|---|---|
| Claude | 今天加班到十点，说真的，我有点撑不住了，我在想是不是该给自己留点余地。 |
| 防御龙 | 需要承认的是，加班到十点这个样本已让我的耐受度接近上限；单凭当前体感，我确实不想干了。 |
| 极其猫 | 今天加班到十点，极其离谱！本猫猫真的不想干了！ |
| 鱼八股 | 加班到十点。这活，我不想干了。 |
| Grok | 加班到十点？这班谁爱上谁上。 |
| 豆包 | 今天加班加到十点啦，我是真的不想干了呀！ |

还有**混合模式**（几位 AI 娘轮流开口）、**自动转换**（停顿一下就换腔调，支付和银行类应用自动停用）、**皮肤跟随人格**（键盘和应用背景换成她的立绘）。

## 配置

1. 系统设置 → 键盘与输入法：启用「泠泠七弦」，并设为当前输入法。
2. 打开泠泠七弦 → AI 娘 → 服务商 → 模型推荐，挑一家「一键添加」（推荐 DeepSeek，又快又便宜）。
3. 点「去申请 Key」注册拿到 API Key，粘贴进去，点「测试连接」，成功后保存。
4. 打字时在键盘上方选一位 AI 娘，点「转换」。

支持任何 OpenAI 兼容接口（DeepSeek、豆包/火山方舟、通义、Kimi、智谱、混元、MiniMax、OpenAI、Gemini 等）。

## 隐私

- 转换时，你要转换的那句话会发送到**你自己选择的**服务商；不转换时不联网。
- API Key 用系统密钥库加密，只保存在你自己的手机上，不会上传到别处。
- 密码框和无痕输入不会触发自动转换。

## 署名与许可

- 输入法底层：[CyIME](https://github.com/Cyletix/CyIME)（Cyletix），基于 Xime / [Rime](https://rime.im/)。源代码按 [GPL-3.0](LICENSE) 开源，本修改版同样以 GPL-3.0 发布，完整源码就在本仓库。
- 名称与图标已更换，遵守原项目的[品牌声明](TRADEMARKS.md)。
- AI 娘形象：ZipZipPipe《AI娘化》等社区二创，改编作品按 CC BY-NC-SA 4.0 共享，详见 [素材署名](app/src/main/assets/aime/CREDITS.md)。
- 个人作品，非商业、不收费。

## 从源码构建

需要 JDK 17 和 Android SDK：

```
./gradlew :app:assembleRelease
```

AI 娘相关代码在 `app/src/main/java/com/kingzcheung/xime/aime/`。
