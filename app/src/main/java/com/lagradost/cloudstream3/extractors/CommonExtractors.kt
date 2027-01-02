package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.inferTypeFromUrl

import com.lagradost.cloudstream3.utils.extractedVideoToExtractorLink

/**
 * CloudStream built-in extractor compatibility classes backed by Zenkai's native
 * `CloudStreamLinkExtractor` + WebView fallback.
 */
open class ZenkaiDelegatedExtractor(
    override val name: String,
    override val mainUrl: String,
    override val requiresReferer: Boolean = false
) : ExtractorApi() {
    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val extracted = runCatching {
            com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.extractAny(
                sourceName = name,
                rawUrl = url,
                referer = referer.orEmpty(),
                depth = 0,
                extractorHint = name
            )
        }.getOrDefault(emptyList())

        for (item in extracted) {
            callback(extractedVideoToExtractorLink(item, name, referer))
        }
    }
}

// Mp4Upload / StreamTape / MixDrop
open class Mp4Upload : ZenkaiDelegatedExtractor("Mp4Upload", "https://www.mp4upload.com")
open class StreamTape : ZenkaiDelegatedExtractor("StreamTape", "https://streamtape.com")
open class StreamTapeNet : ZenkaiDelegatedExtractor("StreamTape", "https://streamtape.net")
open class ShaveTape : ZenkaiDelegatedExtractor("StreamTape", "https://shavetape.cash")
open class StreamTapeXyz : ZenkaiDelegatedExtractor("StreamTape", "https://streamtape.xyz")
open class Watchadsontape : ZenkaiDelegatedExtractor("StreamTape", "https://watchadsontape.com")

open class MixDrop : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.ag")
open class MixDropBz : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.bz")
open class MixDropCh : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.ch")
open class MixDropTo : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.to")
open class MixDropAg : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.ag")
open class MixDropPs : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.ps")
open class Mdy : ZenkaiDelegatedExtractor("MixDrop", "https://mdy48tn97.com")
open class MxDropTo : ZenkaiDelegatedExtractor("MixDrop", "https://mxdrop.to")
open class MixDropSi : ZenkaiDelegatedExtractor("MixDrop", "https://mixdrop.si")

// XStreamCdn / StreamSB / FEmbed
open class XStreamCdn : ZenkaiDelegatedExtractor("XStreamCdn", "https://embedsito.com")
open class StreamSB : ZenkaiDelegatedExtractor("StreamSB", "https://streamsb.net")
open class Sblona : ZenkaiDelegatedExtractor("StreamSB", "https://sblona.com")
open class Vidgomunimesb : ZenkaiDelegatedExtractor("StreamSB", "https://vidgomunimesb.xyz")
open class StreamSilk : ZenkaiDelegatedExtractor("StreamSB", "https://streamsilk.com")
open class StreamSB1 : ZenkaiDelegatedExtractor("StreamSB", "https://sbembed.com")
open class StreamSB2 : ZenkaiDelegatedExtractor("StreamSB", "https://sbembed1.com")
open class StreamSB3 : ZenkaiDelegatedExtractor("StreamSB", "https://sbplay.org")
open class StreamSB4 : ZenkaiDelegatedExtractor("StreamSB", "https://sbembed2.com")
open class StreamSB5 : ZenkaiDelegatedExtractor("StreamSB", "https://sbplay2.com")
open class StreamSB6 : ZenkaiDelegatedExtractor("StreamSB", "https://sbplay2.xyz")
open class StreamSB7 : ZenkaiDelegatedExtractor("StreamSB", "https://sbembed.xyz")
open class StreamSB8 : ZenkaiDelegatedExtractor("StreamSB", "https://lvturbo.com")
open class StreamSB9 : ZenkaiDelegatedExtractor("StreamSB", "https://sbbrisk.com")
open class StreamSB10 : ZenkaiDelegatedExtractor("StreamSB", "https://sbanh.com")
open class StreamSB11 : ZenkaiDelegatedExtractor("StreamSB", "https://sbspeed.com")
open class SBfull : ZenkaiDelegatedExtractor("StreamSB", "https://sbfull.com")
open class Streamhub2 : ZenkaiDelegatedExtractor("Streamhub", "https://streamhub.to")
open class Ssbstream : ZenkaiDelegatedExtractor("StreamSB", "https://ssbstream.net")
open class Sbthe : ZenkaiDelegatedExtractor("StreamSB", "https://sbthe.com")
open class Vidgomunime : ZenkaiDelegatedExtractor("StreamSB", "https://vidgomunime.xyz")
open class Sbflix : ZenkaiDelegatedExtractor("StreamSB", "https://sbflix.xyz")
open class Streamsss : ZenkaiDelegatedExtractor("StreamSB", "https://streamsss.net")
open class Sbspeed : ZenkaiDelegatedExtractor("StreamSB", "https://sbspeed.com")
open class Sbsonic : ZenkaiDelegatedExtractor("StreamSB", "https://sbsonic.com")
open class Sbface : ZenkaiDelegatedExtractor("StreamSB", "https://sbface.com")
open class Sbrapid : ZenkaiDelegatedExtractor("StreamSB", "https://sbrapid.com")
open class Lvturbo : ZenkaiDelegatedExtractor("StreamSB", "https://lvturbo.com")
open class Sbnet : ZenkaiDelegatedExtractor("StreamSB", "https://sbnet.one")
open class Sbasian : ZenkaiDelegatedExtractor("StreamSB", "https://sbasian.pro")
open class Sblongvu : ZenkaiDelegatedExtractor("StreamSB", "https://sblongvu.com")

open class Fastream : ZenkaiDelegatedExtractor("Fastream", "https://fastream.to")
open class Videa : ZenkaiDelegatedExtractor("Videa", "https://videa.hu")
open class FEmbed : ZenkaiDelegatedExtractor("FEmbed", "https://www.fembed.com")
open class FeHD : ZenkaiDelegatedExtractor("FEmbed", "https://fembed-hd.com")
open class Fplayer : ZenkaiDelegatedExtractor("FEmbed", "https://fplayer.info")
open class DBfilm : ZenkaiDelegatedExtractor("FEmbed", "https://dbfilm.bar")
open class Luxubu : ZenkaiDelegatedExtractor("FEmbed", "https://luxubu.review")
open class LayarKaca : ZenkaiDelegatedExtractor("FEmbed", "https://layarkacaxxi.icu")
open class Rasacintaku : ZenkaiDelegatedExtractor("FEmbed", "https://rasacintaku.com")
open class FEnet : ZenkaiDelegatedExtractor("FEmbed", "https://femax20.com")
open class Kotakajair : ZenkaiDelegatedExtractor("FEmbed", "https://kotakajair.xyz")
open class Cdnplayer : ZenkaiDelegatedExtractor("FEmbed", "https://cdnplayer.online")
open class Fembed9hd : ZenkaiDelegatedExtractor("FEmbed", "https://fembed9hd.com")

// Uqload / Upstream / Russian & Turkish hosts
open class Uqload : ZenkaiDelegatedExtractor("Uqload", "https://www.uqload.com")
open class Uqload1 : ZenkaiDelegatedExtractor("Uqload", "https://uqload.to")
open class Uqload2 : ZenkaiDelegatedExtractor("Uqload", "https://uqload.io")
open class Uqloadcx : ZenkaiDelegatedExtractor("Uqload", "https://uqload.cx")
open class Uqloadbz : ZenkaiDelegatedExtractor("Uqload", "https://uqload.bz")
open class UqloadsXyz : ZenkaiDelegatedExtractor("Uqload", "https://uqloads.xyz")
open class Evoload : ZenkaiDelegatedExtractor("Evoload", "https://evoload.io")
open class Evoload1 : ZenkaiDelegatedExtractor("Evoload", "https://www.evoload.io")
open class UpstreamExtractor : ZenkaiDelegatedExtractor("Upstream", "https://upstream.to")
open class Upstream : ZenkaiDelegatedExtractor("Upstream", "https://upstream.to")

open class Odnoklassniki : ZenkaiDelegatedExtractor("Odnoklassniki", "https://odnoklassniki.ru")
open class OkRuSSL : ZenkaiDelegatedExtractor("OkRu", "https://ok.ru")
open class OkRuSSLMobile : ZenkaiDelegatedExtractor("OkRu", "https://m.ok.ru")
open class OkRuHTTP : ZenkaiDelegatedExtractor("OkRu", "http://ok.ru")
open class OkRuHTTPMobile : ZenkaiDelegatedExtractor("OkRu", "http://m.ok.ru")
open class TauVideo : ZenkaiDelegatedExtractor("TauVideo", "https://tau-video.xyz")
open class SibNet : ZenkaiDelegatedExtractor("SibNet", "https://video.sibnet.ru")
open class ContentX : ZenkaiDelegatedExtractor("ContentX", "https://contentx.me")
open class Hotlinger : ZenkaiDelegatedExtractor("Hotlinger", "https://hotlinger.com")
open class FourCX : ZenkaiDelegatedExtractor("FourCX", "https://fourcx.com")
open class PlayRu : ZenkaiDelegatedExtractor("PlayRu", "https://playru.net")
open class FourPlayRu : ZenkaiDelegatedExtractor("FourPlayRu", "https://fourplayru.com")
open class Pichive : ZenkaiDelegatedExtractor("Pichive", "https://pichive.online")
open class FourPichive : ZenkaiDelegatedExtractor("FourPichive", "https://fourpichive.online")
open class HDMomPlayer : ZenkaiDelegatedExtractor("HDMomPlayer", "https://hdmomplayer.com")
open class HDPlayerSystem : ZenkaiDelegatedExtractor("HDPlayerSystem", "https://hdplayersystem.live")
open class VideoSeyred : ZenkaiDelegatedExtractor("VideoSeyred", "https://videoseyred.in")
open class PeaceMakerst : ZenkaiDelegatedExtractor("PeaceMakerst", "https://peacemakerst.com")
open class HDStreamAble : ZenkaiDelegatedExtractor("HDStreamAble", "https://hdstreamable.com")
open class RapidVid : ZenkaiDelegatedExtractor("RapidVid", "https://rapidvid.net")
open class TRsTX : ZenkaiDelegatedExtractor("TRsTX", "https://trstx.org")
open class VidMoxy : ZenkaiDelegatedExtractor("VidMoxy", "https://vidmoxy.com")
open class Sobreatsesuyp : ZenkaiDelegatedExtractor("Sobreatsesuyp", "https://sobreatsesuyp.com")
open class PixelDrain : ZenkaiDelegatedExtractor("PixelDrain", "https://pixeldrain.com")
open class PixelDrainDev : ZenkaiDelegatedExtractor("PixelDrain", "https://pixeldrain.dev")
open class MailRu : ZenkaiDelegatedExtractor("MailRu", "https://my.mail.ru")
open class CloudMailRu : ZenkaiDelegatedExtractor("CloudMailRu", "https://cloud.mail.ru")
open class Sendvid : ZenkaiDelegatedExtractor("Sendvid", "https://sendvid.com")
open class VkExtractor : ZenkaiDelegatedExtractor("VK", "https://vk.com")

// Dood family
open class DoodCxExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.cx")
open class DoodPmExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.pm")
open class DoodToExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.to")
open class DoodSoExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.so")
open class DoodLaExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.la")
open class Dooood : ZenkaiDelegatedExtractor("DoodStream", "https://dooood.com")
open class D0000d : ZenkaiDelegatedExtractor("DoodStream", "https://d0000d.com")
open class D000dCom : ZenkaiDelegatedExtractor("DoodStream", "https://d000d.com")
open class DoodstreamCom : ZenkaiDelegatedExtractor("DoodStream", "https://doodstream.com")
open class DoodWsExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.ws")
open class DoodShExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.sh")
open class DoodWatchExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.watch")
open class DoodWfExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.wf")
open class DoodYtExtractor : ZenkaiDelegatedExtractor("DoodStream", "https://dood.yt")
open class Doodspro : ZenkaiDelegatedExtractor("DoodStream", "https://doods.pro")
open class Dsvplay : ZenkaiDelegatedExtractor("DoodStream", "https://dsvplay.com")
open class Ds2play : ZenkaiDelegatedExtractor("DoodStream", "https://ds2play.com")
open class Ds2video : ZenkaiDelegatedExtractor("DoodStream", "https://ds2video.com")
open class MyVidPlay : ZenkaiDelegatedExtractor("MyVidPlay", "https://myvidplay.com")
open class Doodporn : ZenkaiDelegatedExtractor("DoodStream", "https://dood.ws")
open class Vide0Net : ZenkaiDelegatedExtractor("Vide0", "https://vide0.net")
open class Playmogo : ZenkaiDelegatedExtractor("Playmogo", "https://playmogo.com")

// FileMoon / Filesim / StreamHide
open class Movhide : ZenkaiDelegatedExtractor("Movhide", "https://movhide.pro")
open class StreamhideCom : ZenkaiDelegatedExtractor("Streamhide", "https://streamhide.com")
open class StreamhideTo : ZenkaiDelegatedExtractor("Streamhide", "https://streamhide.to")
open class Wibufile : ZenkaiDelegatedExtractor("Wibufile", "https://wibufile.com")
open class FileMoonIn : ZenkaiDelegatedExtractor("FileMoon", "https://filemoon.in")
open class Moviesm4u : ZenkaiDelegatedExtractor("FileMoon", "https://moviesm4u.com")
open class Filesim : ZenkaiDelegatedExtractor("Filesim", "https://files.im")
open class Multimoviesshg : ZenkaiDelegatedExtractor("FileMoon", "https://multimoviesshg.com")
open class Ahvsh : ZenkaiDelegatedExtractor("FileMoon", "https://ahvsh.com")
open class Guccihide : ZenkaiDelegatedExtractor("FileMoon", "https://guccihide.com")
open class FileMoon : ZenkaiDelegatedExtractor("FileMoon", "https://filemoon.sx")
open class FileMoonSx : ZenkaiDelegatedExtractor("FileMoon", "https://filemoon.to")
open class FilemoonV2 : ZenkaiDelegatedExtractor("FileMoon", "https://filemoon.sx")

// Vidmoly / Voe
open class Vidmoly : ZenkaiDelegatedExtractor("Vidmoly", "https://vidmoly.to")
open class Vidmolyme : ZenkaiDelegatedExtractor("Vidmoly", "https://vidmoly.me")
open class Vidmolyto : ZenkaiDelegatedExtractor("Vidmoly", "https://vidmoly.to")
open class Vidmolybiz : ZenkaiDelegatedExtractor("Vidmoly", "https://vidmoly.biz")
open class Voe : ZenkaiDelegatedExtractor("VOE", "https://voe.sx")
open class VoeExtractor : ZenkaiDelegatedExtractor("VOE", "https://voe.sx")
open class Voe1 : ZenkaiDelegatedExtractor("VOE", "https://voe-unblock.com")
open class Voe2 : ZenkaiDelegatedExtractor("VOE", "https://voeunblock.com")
open class Simpulumlamerop : ZenkaiDelegatedExtractor("VOE", "https://simpulumlamerop.com")
open class Urochsunloath : ZenkaiDelegatedExtractor("VOE", "https://urochsunloath.com")
open class NathanFromSubject : ZenkaiDelegatedExtractor("VOE", "https://nathanfromsubject.com")
open class Yipsu : ZenkaiDelegatedExtractor("VOE", "https://yipsu.su")
open class MetaGnathTuggers : ZenkaiDelegatedExtractor("VOE", "https://metagnathtuggers.com")

// VidHide / CineMM / StreamWish / LuluStream / Byse
open class VidhideExtractor : ZenkaiDelegatedExtractor("VidHide", "https://vidhidepro.com")
open class VidHidePro : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidepro.com")
open class VidHidePro1 : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidefast.com")
open class VidHidePro2 : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidevip.com")
open class VidHidePro3 : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidepre.com")
open class VidHidePro4 : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhideplus.com")
open class VidHidePro5 : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidehub.com")
open class VidHidePro6 : ZenkaiDelegatedExtractor("VidHidePro", "https://callistanise.com")
open class VidHideHub : ZenkaiDelegatedExtractor("VidHidePro", "https://vidhidehub.com")
open class Ryderjet : ZenkaiDelegatedExtractor("VidHidePro", "https://ryderjet.com")
open class VidNest : ZenkaiDelegatedExtractor("VidNest", "https://vidnest.io")
open class Dhtpre : ZenkaiDelegatedExtractor("VidHidePro", "https://dhtpre.com")
open class Dhcplay : ZenkaiDelegatedExtractor("VidHidePro", "https://dhcplay.com")
open class HglinkTo : ZenkaiDelegatedExtractor("HGLink", "https://hglink.to")
open class HgplayCDN : ZenkaiDelegatedExtractor("HGLink", "https://hgplaycdn.com")
open class Habetar : ZenkaiDelegatedExtractor("HGLink", "https://habetar.com")
open class Yuguaab : ZenkaiDelegatedExtractor("HGLink", "https://yuguaab.com")
open class Guxhag : ZenkaiDelegatedExtractor("HGLink", "https://guxhag.com")
open class Auvexiug : ZenkaiDelegatedExtractor("HGLink", "https://auvexiug.com")
open class Xenolyzb : ZenkaiDelegatedExtractor("HGLink", "https://xenolyzb.com")
open class Haxloppd : ZenkaiDelegatedExtractor("HGLink", "https://haxloppd.com")
open class Cavanhabg : ZenkaiDelegatedExtractor("HGLink", "https://cavanhabg.com")
open class Dumbalag : ZenkaiDelegatedExtractor("HGLink", "https://dumbalag.com")
open class Uasopt : ZenkaiDelegatedExtractor("HGLink", "https://uasopt.com")
open class Smoothpre : ZenkaiDelegatedExtractor("Smoothpre", "https://smoothpre.com")
open class Peytonepre : ZenkaiDelegatedExtractor("Peytonepre", "https://peytonepre.com")

open class LuluStream : ZenkaiDelegatedExtractor("LuluStream", "https://lulustream.com")
open class Lulustream1 : ZenkaiDelegatedExtractor("LuluStream", "https://lulustream.to")
open class Lulustream2 : ZenkaiDelegatedExtractor("LuluStream", "https://luluvdo.com")
open class Luluvdoo : ZenkaiDelegatedExtractor("LuluStream", "https://luluvdoo.com")

open class StreamWishExtractor : ZenkaiDelegatedExtractor("StreamWish", "https://streamwish.to")
open class StreamHLS : ZenkaiDelegatedExtractor("StreamHLS", "https://streamhls.to")
open class WishembedPro : ZenkaiDelegatedExtractor("StreamWish", "https://wishembed.pro")
open class CdnwishCom : ZenkaiDelegatedExtractor("StreamWish", "https://cdnwish.com")
open class FlaswishCom : ZenkaiDelegatedExtractor("StreamWish", "https://flaswish.com")
open class SfastwishCom : ZenkaiDelegatedExtractor("StreamWish", "https://sfastwish.com")
open class Playerwish : ZenkaiDelegatedExtractor("StreamWish", "https://playerwish.com")
open class StreamEmbed : ZenkaiDelegatedExtractor("StreamWish", "https://streamembed.net")
open class Mwish : ZenkaiDelegatedExtractor("StreamWish", "https://mwish.pro")
open class Hgcloudto : ZenkaiDelegatedExtractor("StreamWish", "https://hgcloud.to")
open class Dwish : ZenkaiDelegatedExtractor("StreamWish", "https://dwish.pro")
open class Ewish : ZenkaiDelegatedExtractor("StreamWish", "https://ewish.pro")
open class Kswplayer : ZenkaiDelegatedExtractor("StreamWish", "https://kswplayer.info")
open class Wishfast : ZenkaiDelegatedExtractor("StreamWish", "https://wishfast.top")
open class Streamwish2 : ZenkaiDelegatedExtractor("StreamWish", "https://streamwish.com")
open class Strwish : ZenkaiDelegatedExtractor("StreamWish", "https://strwish.xyz")
open class Strwish2 : ZenkaiDelegatedExtractor("StreamWish", "https://strwish.com")
open class Awish : ZenkaiDelegatedExtractor("StreamWish", "https://awish.pro")
open class Obeywish : ZenkaiDelegatedExtractor("StreamWish", "https://obeywish.com")
open class Jodwish : ZenkaiDelegatedExtractor("StreamWish", "https://jodwish.com")
open class Swhoi : ZenkaiDelegatedExtractor("StreamWish", "https://swhoi.com")
open class Multimovies : ZenkaiDelegatedExtractor("StreamWish", "https://multimovies.cloud")
open class Asnwish : ZenkaiDelegatedExtractor("StreamWish", "https://asnwish.com")
open class Nekowish : ZenkaiDelegatedExtractor("StreamWish", "https://nekowish.my.id")
open class Nekostream : ZenkaiDelegatedExtractor("StreamWish", "https://nekostream.nekomoe.xyz")
open class Swdyu : ZenkaiDelegatedExtractor("StreamWish", "https://swdyu.com")
open class Wishonly : ZenkaiDelegatedExtractor("StreamWish", "https://wishonly.site")
open class HlsWish : ZenkaiDelegatedExtractor("StreamWish", "https://hlswish.com")

open class ByseSX : ZenkaiDelegatedExtractor("Byse", "https://byse.sx")
open class Bysezejataos : ZenkaiDelegatedExtractor("Byse", "https://bysezejataos.com")
open class ByseVepoin : ZenkaiDelegatedExtractor("Byse", "https://bysevepoin.com")
open class ByseBuho : ZenkaiDelegatedExtractor("Byse", "https://bysebuho.com")
open class ByseQekaho : ZenkaiDelegatedExtractor("Byse", "https://byseqekaho.com")

// Misc extractors referenced by CS3 plugins
open class Dailymotion : ZenkaiDelegatedExtractor("Dailymotion", "https://www.dailymotion.com")
open class Geodailymotion : ZenkaiDelegatedExtractor("Dailymotion", "https://geo.dailymotion.com")
open class Vtbe : ZenkaiDelegatedExtractor("Vtbe", "https://vtbe.to")
open class EmturbovidExtractor : ZenkaiDelegatedExtractor("Emturbovid", "https://emturbovid.com")
open class Streamlare : ZenkaiDelegatedExtractor("Streamlare", "https://streamlare.com")
open class Jeniusplay : ZenkaiDelegatedExtractor("Jeniusplay", "https://jeniusplay.com")
open class VidStack : ZenkaiDelegatedExtractor("VidStack", "https://vidstack.io")
open class GDMirrorbot : ZenkaiDelegatedExtractor("GDMirrorbot", "https://gdmirrorbot.nl")
open class HubCloud : ZenkaiDelegatedExtractor("HubCloud", "https://hubcloud.lol")
open class GDFlix : ZenkaiDelegatedExtractor("GDFlix", "https://gdflix.dad")
open class Krakenfiles : ZenkaiDelegatedExtractor("Krakenfiles", "https://krakenfiles.com")
open class Gofile : ZenkaiDelegatedExtractor("Gofile", "https://gofile.io")
open class Mediafire : ZenkaiDelegatedExtractor("Mediafire", "https://www.mediafire.com")
open class Cda : ZenkaiDelegatedExtractor("CDA", "https://www.cda.pl")
open class Ztreamhub : ZenkaiDelegatedExtractor("Ztreamhub", "https://ztreamhub.com")
open class Rabbitstream : ZenkaiDelegatedExtractor("Rabbitstream", "https://rabbitstream.net")
open class Dokicloud : ZenkaiDelegatedExtractor("Dokicloud", "https://dokicloud.one")
open class Megacloud : ZenkaiDelegatedExtractor("Megacloud", "https://megacloud.tv")
open class BigwarpIO : ZenkaiDelegatedExtractor("Bigwarp", "https://bigwarp.io")
open class BigwarpArt : ZenkaiDelegatedExtractor("Bigwarp", "https://bigwarp.art")
open class BgwpCC : ZenkaiDelegatedExtractor("Bigwarp", "https://bgwp.cc")
open class SecvideoOnline : ZenkaiDelegatedExtractor("Secvideo", "https://secvideo1.online")
open class FsstOnline : ZenkaiDelegatedExtractor("Fsst", "https://fsst.online")
open class CsstOnline : ZenkaiDelegatedExtractor("Csst", "https://csst.online")
open class DsstOnline : ZenkaiDelegatedExtractor("Dsst", "https://dsst.online")
open class Vidsonic : ZenkaiDelegatedExtractor("Vidsonic", "https://vidsonic.com")
open class Vixeo : ZenkaiDelegatedExtractor("Vixeo", "https://vixeo.com")
open class InternetArchive : ZenkaiDelegatedExtractor("InternetArchive", "https://archive.org")
open class Techinmind : ZenkaiDelegatedExtractor("Techinmind", "https://stream.techinmind.space")
open class Server1uns : ZenkaiDelegatedExtractor("Server1uns", "https://server1uns.com")
open class VinovoSi : ZenkaiDelegatedExtractor("Vinovo", "https://vinovo.si")
open class VinovoTo : ZenkaiDelegatedExtractor("Vinovo", "https://vinovo.to")
open class Vidoza : ZenkaiDelegatedExtractor("Vidoza", "https://vidoza.net")
open class Videzz : ZenkaiDelegatedExtractor("Videzz", "https://videzz.net")
open class Up4Stream : ZenkaiDelegatedExtractor("Up4Stream", "https://up4stream.com")
open class Up4FunTop : ZenkaiDelegatedExtractor("Up4Fun", "https://up4fun.top")
open class GUpload : ZenkaiDelegatedExtractor("GUpload", "https://gupload.xyz")
open class Flyfile : ZenkaiDelegatedExtractor("Flyfile", "https://flyfile.cc")
open class Firestream : ZenkaiDelegatedExtractor("Firestream", "https://firestream.one")
open class FirestreamSite : ZenkaiDelegatedExtractor("Firestream", "https://firestream.site")
open class Vids : ZenkaiDelegatedExtractor("Vids", "https://vids.one")
open class Playmate : ZenkaiDelegatedExtractor("Playmate", "https://playmate.one")
open class Hexload : ZenkaiDelegatedExtractor("Hexload", "https://hexload.com")
open class PlayLtXyz : ZenkaiDelegatedExtractor("PlayLtXyz", "https://play.lt.xyz")
open class Zplayer : ZenkaiDelegatedExtractor("Zplayer", "https://zplayer.live")
open class ZplayerV2 : ZenkaiDelegatedExtractor("Zplayer", "https://v2.zplayer.live")
open class Maxstream : ZenkaiDelegatedExtractor("Maxstream", "https://maxstream.video")
open class Tantifilm : ZenkaiDelegatedExtractor("Tantifilm", "https://tantifilm.org")
open class Userload : ZenkaiDelegatedExtractor("Userload", "https://userload.co")
open class Supervideo : ZenkaiDelegatedExtractor("Supervideo", "https://supervideo.cc")
open class Streamcash : ZenkaiDelegatedExtractor("Streamcash", "https://streamcash.one")
open class PlayerVoxzer : ZenkaiDelegatedExtractor("PlayerVoxzer", "https://player.voxzer.org")
open class Blogger : ZenkaiDelegatedExtractor("Blogger", "https://www.blogger.com")
open class YourUpload : ZenkaiDelegatedExtractor("YourUpload", "https://www.yourupload.com")
open class Hxfile : ZenkaiDelegatedExtractor("Hxfile", "https://hxfile.co")
open class KotakAnimeid : ZenkaiDelegatedExtractor("KotakAnimeid", "https://kotakanimeid.com")
open class Neonime8n : ZenkaiDelegatedExtractor("Neonime", "https://neonime8n.com")
open class Neonime7n : ZenkaiDelegatedExtractor("Neonime", "https://neonime7n.com")
open class Yufiles : ZenkaiDelegatedExtractor("Yufiles", "https://yufiles.com")
open class Aico : ZenkaiDelegatedExtractor("Aico", "https://aico.pw")
open class JWPlayer : ZenkaiDelegatedExtractor("JWPlayer", "https://www.jwplayer.com")
open class Meownime : ZenkaiDelegatedExtractor("Meownime", "https://meownime.moe")
open class DesuArcg : ZenkaiDelegatedExtractor("DesuArcg", "https://desustream.me")
open class DesuOdchan : ZenkaiDelegatedExtractor("DesuOdchan", "https://desustream.info")
open class DesuOdvip : ZenkaiDelegatedExtractor("DesuOdvip", "https://odvip.desustream.info")
open class DesuDrive : ZenkaiDelegatedExtractor("DesuDrive", "https://desustream.com")
open class Keephealth : ZenkaiDelegatedExtractor("Keephealth", "https://keephealth.info")
open class StreamM4u : ZenkaiDelegatedExtractor("StreamM4u", "https://streamm4u.com")
open class Vicloud : ZenkaiDelegatedExtractor("Vicloud", "https://vicloud.info")
open class Uservideo : ZenkaiDelegatedExtractor("Uservideo", "https://uservideo.xyz")
open class Userscloud : ZenkaiDelegatedExtractor("Userscloud", "https://userscloud.com")
open class HubuCloud : ZenkaiDelegatedExtractor("HubuCloud", "https://hubucloud.com")
open class Vido : ZenkaiDelegatedExtractor("Vido", "https://vido.lol")
open class Linkbox : ZenkaiDelegatedExtractor("Linkbox", "https://www.linkbox.to")
open class Acefile : ZenkaiDelegatedExtractor("Acefile", "https://acefile.co")
open class Embedgram : ZenkaiDelegatedExtractor("Embedgram", "https://embedgram.com")
open class Mvidoo : ZenkaiDelegatedExtractor("Mvidoo", "https://mvidoo.com")
open class Streamplay : ZenkaiDelegatedExtractor("Streamplay", "https://streamplay.to")
open class Tubeless : ZenkaiDelegatedExtractor("Tubeless", "https://tubeless.to")
open class Moviehab : ZenkaiDelegatedExtractor("Moviehab", "https://moviehab.com")
open class MoviehabNet : ZenkaiDelegatedExtractor("Moviehab", "https://moviehab.net")
open class StreamoUpload : ZenkaiDelegatedExtractor("StreamoUpload", "https://streamoupload.com")
open class Vidara : ZenkaiDelegatedExtractor("Vidara", "https://vidara.so")
open class Vidavaca : ZenkaiDelegatedExtractor("Vidara", "https://vidavaca.com")
open class Vidaraa : ZenkaiDelegatedExtractor("Vidara", "https://vidaraa.com")
open class Vidaraw : ZenkaiDelegatedExtractor("Vidara", "https://vidaraw.com")
open class Vidarax : ZenkaiDelegatedExtractor("Vidara", "https://vidarax.com")
open class VidaraSo : ZenkaiDelegatedExtractor("Vidara", "https://vidara.so")
open class Vidaratem : ZenkaiDelegatedExtractor("Vidara", "https://vidaratem.com")
open class VidaaraxCom : ZenkaiDelegatedExtractor("Vidara", "https://vidaarax.com")
open class VidaaraxNet : ZenkaiDelegatedExtractor("Vidara", "https://vidaarax.net")
open class Odysseusa : ZenkaiDelegatedExtractor("Odysseusa", "https://odysseusa.com")
open class Handfacesnap : ZenkaiDelegatedExtractor("Handfacesnap", "https://handfacesnap.com")
open class Namefacesnap : ZenkaiDelegatedExtractor("Namefacesnap", "https://namefacesnap.com")
open class Thebesthostertv : ZenkaiDelegatedExtractor("Thebesthostertv", "https://thebesthostertv.com")
open class Vidmatrixa : ZenkaiDelegatedExtractor("Vidmatrixa", "https://vidmatrixa.com")
open class VidChampions : ZenkaiDelegatedExtractor("VidChampions", "https://vidchampions.com")
open class Antarcticadocs : ZenkaiDelegatedExtractor("Antarcticadocs", "https://antarcticadocs.com")
open class Nameitweb : ZenkaiDelegatedExtractor("Nameitweb", "https://nameitweb.com")
open class GamoVideo : ZenkaiDelegatedExtractor("GamoVideo", "https://gamovideo.com")
open class Gdriveplayerapi : ZenkaiDelegatedExtractor("Gdriveplayer", "https://api.gdriveplayer.us")
open class Gdriveplayerapp : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.app")
open class Gdriveplayerfun : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.fun")
open class Gdriveplayerio : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.io")
open class Gdriveplayerme : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.me")
open class Gdriveplayerbiz : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.biz")
open class Gdriveplayerorg : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.org")
open class Gdriveplayerus : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.us")
open class Gdriveplayerco : ZenkaiDelegatedExtractor("Gdriveplayer", "https://gdriveplayer.co")
open class GoodstreamExtractor : ZenkaiDelegatedExtractor("Goodstream", "https://goodstream.uno")
open class Gdriveplayer : ZenkaiDelegatedExtractor("Gdriveplayer", "https://database.gdriveplayer.us")
open class DatabaseGdrive : ZenkaiDelegatedExtractor("Gdriveplayer", "https://databasegdriveplayer.xyz")
open class DatabaseGdrive2 : ZenkaiDelegatedExtractor("Gdriveplayer", "https://databasegdriveplayer.co")
open class YoutubeExtractor : ZenkaiDelegatedExtractor("YouTube", "https://www.youtube.com")
open class YoutubeShortLinkExtractor : ZenkaiDelegatedExtractor("YouTube", "https://youtu.be")
open class YoutubeMobileExtractor : ZenkaiDelegatedExtractor("YouTube", "https://m.youtube.com")
open class YoutubeNoCookieExtractor : ZenkaiDelegatedExtractor("YouTube", "https://www.youtube-nocookie.com")

val builtInExtractorApis: List<ExtractorApi> by lazy {
    listOf(
        Mp4Upload(),
        StreamTape(),
        StreamTapeNet(),
        ShaveTape(),
        StreamTapeXyz(),
        Watchadsontape(),
        MixDropBz(),
        MixDropCh(),
        MixDropTo(),
        MixDropAg(),
        MixDrop(),
        MixDropPs(),
        Mdy(),
        MxDropTo(),
        MixDropSi(),
        XStreamCdn(),
        StreamSB(),
        Sblona(),
        Vidgomunimesb(),
        StreamSilk(),
        StreamSB1(),
        StreamSB2(),
        StreamSB3(),
        StreamSB4(),
        StreamSB5(),
        StreamSB6(),
        StreamSB7(),
        StreamSB8(),
        StreamSB9(),
        StreamSB10(),
        StreamSB11(),
        SBfull(),
        Streamhub2(),
        Ssbstream(),
        Sbthe(),
        Vidgomunime(),
        Sbflix(),
        Streamsss(),
        Sbspeed(),
        Sbsonic(),
        Sbface(),
        Sbrapid(),
        Lvturbo(),
        Fastream(),
        Videa(),
        FEmbed(),
        FeHD(),
        Fplayer(),
        DBfilm(),
        Luxubu(),
        LayarKaca(),
        Rasacintaku(),
        FEnet(),
        Kotakajair(),
        Cdnplayer(),
        Uqload(),
        Uqload1(),
        Uqload2(),
        Uqloadcx(),
        Uqloadbz(),
        UqloadsXyz(),
        Evoload(),
        Evoload1(),
        UpstreamExtractor(),
        Upstream(),
        Odnoklassniki(),
        TauVideo(),
        SibNet(),
        ContentX(),
        Hotlinger(),
        FourCX(),
        PlayRu(),
        FourPlayRu(),
        Pichive(),
        FourPichive(),
        HDMomPlayer(),
        HDPlayerSystem(),
        VideoSeyred(),
        PeaceMakerst(),
        HDStreamAble(),
        RapidVid(),
        TRsTX(),
        VidMoxy(),
        Sobreatsesuyp(),
        PixelDrain(),
        PixelDrainDev(),
        MailRu(),
        OkRuSSL(),
        OkRuSSLMobile(),
        OkRuHTTP(),
        OkRuHTTPMobile(),
        Sendvid(),
        DoodCxExtractor(),
        DoodPmExtractor(),
        DoodToExtractor(),
        DoodSoExtractor(),
        DoodLaExtractor(),
        Dooood(),
        D0000d(),
        D000dCom(),
        DoodstreamCom(),
        DoodWsExtractor(),
        DoodShExtractor(),
        DoodWatchExtractor(),
        DoodWfExtractor(),
        DoodYtExtractor(),
        Doodspro(),
        Dsvplay(),
        Zplayer(),
        ZplayerV2(),
        Maxstream(),
        Tantifilm(),
        Userload(),
        Supervideo(),
        Streamcash(),
        PlayerVoxzer(),
        Blogger(),
        YourUpload(),
        Hxfile(),
        KotakAnimeid(),
        Neonime8n(),
        Neonime7n(),
        Yufiles(),
        Aico(),
        JWPlayer(),
        Meownime(),
        DesuArcg(),
        DesuOdchan(),
        DesuOdvip(),
        DesuDrive(),
        Keephealth(),
        Sbnet(),
        Sbasian(),
        Sblongvu(),
        Fembed9hd(),
        StreamM4u(),
        Krakenfiles(),
        Gofile(),
        Vicloud(),
        Uservideo(),
        Userscloud(),
        HubuCloud(),
        Movhide(),
        StreamhideCom(),
        StreamhideTo(),
        Wibufile(),
        FileMoonIn(),
        Moviesm4u(),
        Filesim(),
        Multimoviesshg(),
        Ahvsh(),
        Guccihide(),
        FileMoon(),
        FileMoonSx(),
        FilemoonV2(),
        Vido(),
        Linkbox(),
        Acefile(),
        Embedgram(),
        Mvidoo(),
        Streamplay(),
        Vidmoly(),
        Vidmolyme(),
        Vidmolyto(),
        Vidmolybiz(),
        Voe(),
        VoeExtractor(),
        Voe1(),
        Voe2(),
        Tubeless(),
        Moviehab(),
        MoviehabNet(),
        Jeniusplay(),
        StreamoUpload(),
        Vidara(),
        Vidavaca(),
        Vidaraa(),
        Vidaraw(),
        Vidarax(),
        VidaraSo(),
        Vidaratem(),
        VidaaraxCom(),
        VidaaraxNet(),
        Odysseusa(),
        Handfacesnap(),
        Namefacesnap(),
        Thebesthostertv(),
        Vidmatrixa(),
        VidChampions(),
        Antarcticadocs(),
        Nameitweb(),
        GamoVideo(),
        Gdriveplayerapi(),
        Gdriveplayerapp(),
        Gdriveplayerfun(),
        Gdriveplayerio(),
        Gdriveplayerme(),
        Gdriveplayerbiz(),
        Gdriveplayerorg(),
        Gdriveplayerus(),
        Gdriveplayerco(),
        GoodstreamExtractor(),
        Gdriveplayer(),
        DatabaseGdrive(),
        DatabaseGdrive2(),
        Mediafire(),
        YoutubeExtractor(),
        YoutubeShortLinkExtractor(),
        YoutubeMobileExtractor(),
        YoutubeNoCookieExtractor(),
        Streamlare(),
        PlayLtXyz(),
        Cda(),
        Dailymotion(),
        Ztreamhub(),
        Rabbitstream(),
        Dokicloud(),
        Megacloud(),
        VidhideExtractor(),
        VidHidePro(),
        VidHidePro1(),
        VidHidePro2(),
        VidHidePro3(),
        VidHidePro4(),
        VidHidePro5(),
        VidHidePro6(),
        VidHideHub(),
        Ryderjet(),
        VidNest(),
        Dhtpre(),
        Dhcplay(),
        HglinkTo(),
        HgplayCDN(),
        Habetar(),
        Yuguaab(),
        Guxhag(),
        Auvexiug(),
        Xenolyzb(),
        Haxloppd(),
        Cavanhabg(),
        Dumbalag(),
        Uasopt(),
        Smoothpre(),
        Peytonepre(),
        LuluStream(),
        Lulustream1(),
        Lulustream2(),
        Luluvdoo(),
        StreamWishExtractor(),
        StreamHLS(),
        BigwarpIO(),
        BigwarpArt(),
        BgwpCC(),
        WishembedPro(),
        CdnwishCom(),
        FlaswishCom(),
        SfastwishCom(),
        Playerwish(),
        StreamEmbed(),
        EmturbovidExtractor(),
        Vtbe(),
        SecvideoOnline(),
        FsstOnline(),
        CsstOnline(),
        DsstOnline(),
        Simpulumlamerop(),
        Urochsunloath(),
        NathanFromSubject(),
        Yipsu(),
        MetaGnathTuggers(),
        Geodailymotion(),
        Mwish(),
        Hgcloudto(),
        Dwish(),
        Ewish(),
        Kswplayer(),
        Wishfast(),
        Streamwish2(),
        Strwish(),
        Strwish2(),
        Awish(),
        Obeywish(),
        Jodwish(),
        Swhoi(),
        Multimovies(),
        Doodporn(),
        Asnwish(),
        Nekowish(),
        Nekostream(),
        Swdyu(),
        Wishonly(),
        Ds2play(),
        Ds2video(),
        Vidsonic(),
        Vixeo(),
        InternetArchive(),
        VidStack(),
        GDMirrorbot(),
        Techinmind(),
        Server1uns(),
        VinovoSi(),
        VinovoTo(),
        Vidoza(),
        Videzz(),
        CloudMailRu(),
        HubCloud(),
        GDFlix(),
        VkExtractor(),
        Bysezejataos(),
        ByseSX(),
        ByseVepoin(),
        ByseBuho(),
        MyVidPlay(),
        Playmogo(),
        Vide0Net(),
        Up4Stream(),
        Up4FunTop(),
        GUpload(),
        HlsWish(),
        ByseQekaho(),
        Flyfile(),
        Firestream(),
        FirestreamSite(),
        Vids(),
        Playmate(),
        Hexload()
    )
}
