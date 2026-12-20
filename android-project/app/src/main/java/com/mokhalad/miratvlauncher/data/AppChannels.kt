package com.mokhalad.miratvlauncher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppChannelProgram(val title:String,val image:String,val url:String)
data class AppChannel(val id:Long,val name:String,val owner:String,val programs:List<AppChannelProgram>)

/** Channels are attached only to their installed, visible owner, never to another app. */
internal fun channelsByVisibleApp(
    channels: List<AppChannel>,
    appPackages: Set<String>
): Map<String, List<AppChannel>> = channels
    .filter { it.owner in appPackages && it.programs.isNotEmpty() }
    .groupBy { it.owner }

internal data class ChannelProgramEntry(
    val key: String,
    val channel: AppChannel,
    val program: AppChannelProgram
)

internal fun channelProgramEntries(channels: List<AppChannel>): List<ChannelProgramEntry> =
    channels.flatMap { channel ->
        channel.programs.mapIndexed { index, program ->
            ChannelProgramEntry("${channel.id}:$index", channel, program)
        }
    }


/** Read only what the OEM TV provider makes visible to this unprivileged launcher. */
object AppChannels {
    suspend fun load(context:Context):List<AppChannel> = withContext(Dispatchers.IO) {
        val resolver=context.contentResolver
        val channels=mutableListOf<AppChannel>()
        val channelUri=Uri.parse("content://android.media.tv/channel")
        val programsUri=Uri.parse("content://android.media.tv/preview_program")
        try{
            resolver.query(channelUri,arrayOf("_id","display_name","package_name","type"),null,null,null)?.use{cursor->
                while(cursor.moveToNext()&&channels.size<12){
                    if(cursor.getString(3)!="TYPE_PREVIEW")continue
                    val id=cursor.getLong(0)
                    val owner=cursor.getString(2).orEmpty()
                    val name=cursor.getString(1).orEmpty()
                    if(owner.isBlank()||name.isBlank())continue
                    val programs=mutableListOf<AppChannelProgram>()
                    runCatching{
                        resolver.query(programsUri.buildUpon().appendQueryParameter("channel",id.toString()).build(),arrayOf("title","poster_art_uri","intent_uri","package_name"),null,null,null)?.use{rows->
                            while(rows.moveToNext()&&programs.size<12){
                                if(rows.getString(3)!=owner)continue
                                val title=rows.getString(0).orEmpty()
                                val image=rows.getString(1).orEmpty()
                                if(title.isNotBlank())programs.add(AppChannelProgram(title,image.takeIf{it.startsWith("https://")||it.startsWith("content://android.media.tv/")}.orEmpty(),rows.getString(2).orEmpty()))
                            }
                        }
                    }
                    if(programs.isNotEmpty())channels.add(AppChannel(id,name,owner,programs))
                }
            }
        }catch(_:SecurityException){}catch(_:IllegalArgumentException){}
        channels
    }
    fun open(context:Context,owner:String,program:AppChannelProgram):Boolean=runCatching{
        val parsed=Intent.parseUri(program.url,Intent.URI_INTENT_SCHEME)
        val data=parsed.data ?: return false
        if(data.scheme !in setOf("https","http","youtube","vnd.youtube"))return false
        val safe=Intent(Intent.ACTION_VIEW,data).setPackage(owner).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(safe);true
    }.getOrDefault(false)
}
