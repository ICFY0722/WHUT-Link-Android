# 校园网助手 1.0 beta 1

武汉理工大学非官方安卓工具，供本人在已获授权的校园网上使用。Android 9 及以上。需要先在手机系统里连接 Wi-Fi。应用仅处理 Wi-Fi 已连接后的网页认证，不会替你开通宽带、切换无线网络、绕过验证码或强制其他设备下线。

[下载安卓 APK](https://github.com/ICFY0722/WHUT-Link-Android/releases/tag/v1.0-beta1) · Android 9 及以上 · 测试版

> 校内 HTTP 认证不加密，存在窃听和伪造风险。首次使用前请阅读下方的传输与兼容性说明。尚未在校内实测。

## 使用

1. 在应用中保存本人校园卡卡号和统一身份认证密码。两种 Wi-Fi 默认共用一套账号。系统权限请选择使用期间允许精确位置，打开系统定位并允许通知。应用通过 Wi-Fi 信息识别网络，不读取 GPS 坐标。
2. 连到 WHUT-ISP 或 WHUT-WLAN，在可信的校园环境里点对应网络，核对接入点，了解传输风险后再决定是否信任。默认逐个接入点确认。勾选漫游后会信任该名称下的全部接入点，增加同名假热点风险。可随时点网络撤销信任。
3. 点「开启自动登录」。在另一种 Wi-Fi 下重复确认。可以先启动服务再连接。保留前台通知，系统限制后台时需允许后台运行。手机重启或服务被结束后需重新开启。
4. 无法确认门户时使用系统登录页。若提示暂停，网页手动处理验证码、密码错误或欠费后再点「重新检测」。运营商账号单独掉线时需自行重拨。
5. 在「校园网账号」中可删除账号和信任记录。应用不含第三方统计或更新组件。

## 传输与兼容性

应用在本机用 Android Keystore 密钥和 AES-GCM 加密配置。已信任网络上会访问 Microsoft Connect Test 的 HTTP 探针，该请求不带账号、密码、登录 Cookie。对已识别的登录页校验目标地址、Wi-Fi、接入点及本机 IPv4 等信息。认证数据仅向固定的校内 HTTP 接口提交，禁用自动跟随重定向。HTTP 传输不加密，无法保证服务器身份，可能遭窃听或伪造。如果不能接受此风险，勿录入凭据，优先使用学校无感知认证。

支持 172.30.21.100 的 whut 或 isp 门户，及 172.30.16.34 上携带可校验本机 IP、接入参数及 user_mac 的旧 ISP 入口。服务器地址、页面字段、登录流程不同，或重定向缺少可验证的 IP 等信息时会停止自动提交。协议基于公开资料独立实现，未在校园网现场验证。测试结果只反映模拟响应与模拟器功能。

## 开发与测试

使用 Windows、PowerShell、JDK 21、Android SDK Platform 35 和 Build Tools 36.0.0。将 ANDROID_HOME 指向 SDK，并把 JDK 的 bin 目录加入 PATH。在本目录执行 ./build.ps1，输出到相邻 build 目录。脚本为个人测试生成本地签名密钥及口令文件，请妥善保管，切勿提交或发送给他人。源码包不含本次 APK 的私钥，独立编译的版本签名不同。

JVM 模拟测试使用 Maven Central 的 org.json:json:20240303，下载为 json.jar 后执行

    javac -encoding UTF-8 -cp json.jar -d test-classes src/net/whutlink/Portal.java tests/ProtocolTest.java
    java -cp "json.jar;test-classes" net.whutlink.ProtocolTest

## 参考资料

- https://nic.whut.edu.cn/service_guides/network/202609/t20260904_1415668.html
- https://github.com/Liunian520/campus-network-guardian
- https://github.com/zhxycn/WHUT-WLAN
- https://github.com/376793/whut-campus-login
- https://github.com/lxidea/whut-online-keeper
- https://developer.android.com/privacy-and-security/keystore
