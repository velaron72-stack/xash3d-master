package in.celest.xash3d;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/**
 * Foreground-сервис. Единственная задача — не дать системе убить процесс,
 * пока движок работает в фоне (свёрнутое приложение, выключенный экран).
 * Особенно важно, когда через create_server поднят сервер: если процесс
 * убьют, все подключённые игроки моментально отвалятся.
 */
public class XashService extends Service
{
	private static final String CHANNEL_ID = "xash3d_engine";
	private static final int NOTIFICATION_ID = 1;

	@Override
	public int onStartCommand( Intent intent, int flags, int startId )
	{
		startForeground( NOTIFICATION_ID, buildNotification() );
		return START_STICKY;
	}

	private Notification buildNotification()
	{
		if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.O )
		{
			NotificationManager nm = getSystemService( NotificationManager.class );
			NotificationChannel channel = new NotificationChannel(
				CHANNEL_ID, "Xash3D Engine", NotificationManager.IMPORTANCE_LOW );
			channel.setDescription( "Держит движок и сервер активными в фоне" );
			nm.createNotificationChannel( channel );
		}

		Intent activityIntent = new Intent( this, XashActivity.class );
		activityIntent.setAction( "in.celest.xash3d.START" );
		int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
			? PendingIntent.FLAG_IMMUTABLE : 0;
		PendingIntent pi = PendingIntent.getActivity( this, 0, activityIntent, flags );

		Notification.Builder builder;
		if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.O )
			builder = new Notification.Builder( this, CHANNEL_ID );
		else
			builder = new Notification.Builder( this );

		builder.setContentTitle( "Xash3D" )
			.setContentText( "Движок работает в фоне" )
			.setSmallIcon( android.R.drawable.ic_media_play )
			.setContentIntent( pi )
			.setOngoing( true );

		return builder.build();
	}

	@Override
	public IBinder onBind( Intent intent )
	{
		return null;
	}
}
