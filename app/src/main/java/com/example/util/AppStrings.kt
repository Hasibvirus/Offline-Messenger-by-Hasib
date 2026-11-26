package com.example.util

import com.example.model.LanguageMode

data class LocalizedCopy(
  val appName: String,
  val tagline: String,
  val dashboard: String,
  val nearby: String,
  val chats: String,
  val walkie: String,
  val settings: String,
  val nearbyDevices: String,
  val privateChats: String,
  val myGroups: String,
  val walkieTalkie: String,
  val fileSharing: String,
  val emergencySos: String,
  val groupPolls: String,
  val messageHistory: String,
  val voiceMessages: String,
  val memberManagement: String,
  val groupSettings: String,
  val permissionsGuide: String,
  val aboutApp: String,
  val offlineReady: String,
  val noNearbyPeers: String,
  val connected: String,
  val scanning: String,
  val advertising: String,
  val disconnected: String,
  val createPrivateRoom: String,
  val joinPrivateRoom: String,
  val createGroup: String,
  val joinGroup: String,
  val pushToTalkHint: String,
  val transmitting: String,
  val sosWarningBanner: String,
  val sendSos: String,
  val markResolved: String,
)

object AppStrings {
  private val english =
    LocalizedCopy(
      appName = "Offline Messenger",
      tagline = "Zero-Internet Peer-to-Peer Field Comms",
      dashboard = "Dashboard",
      nearby = "Nearby",
      chats = "Chats",
      walkie = "Walkie",
      settings = "Settings",
      nearbyDevices = "Nearby Devices",
      privateChats = "Private Chats",
      myGroups = "My Groups",
      walkieTalkie = "Walkie-Talkie",
      fileSharing = "File Sharing",
      emergencySos = "Emergency SOS",
      groupPolls = "Group Polls",
      messageHistory = "Message History",
      voiceMessages = "Voice Notes",
      memberManagement = "Member Management",
      groupSettings = "Group Settings",
      permissionsGuide = "Permissions Guide",
      aboutApp = "About Offline Messenger",
      offlineReady = "Offline P2P Ready",
      noNearbyPeers =
        "No nearby peers connected. Turn on Wi-Fi, Hotspot, or Bluetooth to connect.",
      connected = "Connected",
      scanning = "Scanning",
      advertising = "Visible",
      disconnected = "Offline",
      createPrivateRoom = "Create Private Room",
      joinPrivateRoom = "Join Private Room",
      createGroup = "Create Group",
      joinGroup = "Join Group",
      pushToTalkHint = "Hold to Speak",
      transmitting = "Transmitting Live...",
      sosWarningBanner =
        "Broadcasts only to connected nearby Offline Messenger peers. Does NOT dial 911/999 or share GPS.",
      sendSos = "HOLD OR TAP TO SEND SOS",
      markResolved = "Mark Resolved",
    )

  private val bengali =
    LocalizedCopy(
      appName = "অফলাইন মেসেঞ্জার",
      tagline = "ইন্টারনেট ছাড়াই পিয়ার-টু-পিয়ার যোগাযোগ",
      dashboard = "ড্যাশবোর্ড",
      nearby = "নিকটবর্তী",
      chats = "চ্যাট",
      walkie = "ওয়াকি-টকি",
      settings = "সেটিংস",
      nearbyDevices = "নিকটবর্তী ডিভাইস",
      privateChats = "প্রাইভেট চ্যাট",
      myGroups = "আমার গ্রুপ",
      walkieTalkie = "ওয়াকি-টকি",
      fileSharing = "ফাইল শেয়ারিং",
      emergencySos = "জরুরি SOS",
      groupPolls = "গ্রুপ পোল",
      messageHistory = "মেসেজ হিস্ট্রি",
      voiceMessages = "ভয়েস মেসেজ",
      memberManagement = "সদস্য ব্যবস্থাপনা",
      groupSettings = "গ্রুপ সেটিংস",
      permissionsGuide = "অনুমতি নির্দেশিকা",
      aboutApp = "অ্যাপ সম্পর্কে",
      offlineReady = "অফলাইন P2P প্রস্তুত",
      noNearbyPeers =
        "কোনো নিকটবর্তী ডিভাইস যুক্ত নেই। যুক্ত হতে ওয়াই-ফাই, হটস্পট বা ব্লুটুথ চালু করুন।",
      connected = "যুক্ত",
      scanning = "অনুসন্ধান",
      advertising = "দৃশ্যমান",
      disconnected = "বিচ্ছিন্ন",
      createPrivateRoom = "প্রাইভেট রুম তৈরি",
      joinPrivateRoom = "প্রাইভেট রুমে যোগ",
      createGroup = "গ্রুপ তৈরি",
      joinGroup = "গ্রুপে যোগ",
      pushToTalkHint = "কথা বলতে চেপে ধরুন",
      transmitting = "সরাসরি সম্প্রচার হচ্ছে...",
      sosWarningBanner =
        "শুধুমাত্র যুক্ত থাকা নিকটবর্তী অফলাইন মেসেঞ্জার সদস্যদের কাছে সতর্কতা পাঠায়। জরুরি সেবায় কল করে না বা GPS পাঠায় না।",
      sendSos = "SOS সতর্কতা পাঠাতে চাপুন",
      markResolved = "সমাধান হয়েছে",
    )

  fun get(mode: LanguageMode): LocalizedCopy =
    when (mode) {
      LanguageMode.ENGLISH -> english
      LanguageMode.BENGALI -> bengali
    }
}
