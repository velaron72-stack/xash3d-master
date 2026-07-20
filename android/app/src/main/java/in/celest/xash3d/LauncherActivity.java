package in.celest.xash3d;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/**
 * Простой стартовый экран: проверяет папку данных игры (xash/valve на
 * внутреннем хранилище) и запускает XashActivity. Полноценные настройки
 * (выбор папки, разрешение экрана, командная строка) из оригинального
 * приложения сюда намеренно не перенесены — cм. res/layout/activity_launcher.xml
 * как референс на будущее, если понадобится их восстановить.
 */
public class LauncherActivity extends Activity
{
	private TextView mStatusText;

	@Override
	protected void onCreate( Bundle savedInstanceState )
	{
		super.onCreate( savedInstanceState );

		LinearLayout root = new LinearLayout( this );
		root.setOrientation( LinearLayout.VERTICAL );
		root.setBackgroundColor( Color.parseColor( "#FF252525" ));
		root.setGravity( Gravity.CENTER );
		int pad = dp( 24 );
		root.setPadding( pad, pad, pad, pad );

		TextView title = new TextView( this );
		title.setText( "Xash3D" );
		title.setTextColor( Color.WHITE );
		title.setTextSize( 28 );
		title.setGravity( Gravity.CENTER );
		root.addView( title );

		mStatusText = new TextView( this );
		mStatusText.setTextColor( Color.LTGRAY );
		mStatusText.setTextSize( 14 );
		mStatusText.setGravity( Gravity.CENTER );
		mStatusText.setPadding( 0, dp( 16 ), 0, dp( 24 ));
		root.addView( mStatusText );

		Button playButton = new Button( this );
		playButton.setText( "Играть" );
		playButton.setOnClickListener( new View.OnClickListener()
		{
			@Override
			public void onClick( View v )
			{
				startEngine();
			}
		} );
		LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
			LinearLayout.LayoutParams.MATCH_PARENT, dp( 56 ));
		root.addView( playButton, btnParams );

		setContentView( root );
		updateStatus();

		requestStoragePermissionIfNeeded();
	}

	@Override
	protected void onResume()
	{
		super.onResume();
		updateStatus();
	}

	private void updateStatus()
	{
		File gameDir = new File( android.os.Environment.getExternalStorageDirectory(), "xash" );
		if( !gameDir.exists() ) gameDir.mkdirs();

		File valve = new File( gameDir, "valve" );
		if( valve.exists() && valve.isDirectory() )
		{
			mStatusText.setText( "Данные игры найдены:\n" + gameDir.getAbsolutePath() );
		}
		else
		{
			mStatusText.setText(
				"Скопируй папку \"valve\" (файлы Half-Life) в:\n" +
				gameDir.getAbsolutePath() + "\n\n" +
				"Можно нажать \"Играть\" уже сейчас — консоль движка\n" +
				"доступна в любом случае для команд create_server / connect." );
		}
	}

	private void startEngine()
	{
		Intent intent = new Intent( this, XashActivity.class );
		intent.setAction( "in.celest.xash3d.START" );
		startActivity( intent );
	}

	private void requestStoragePermissionIfNeeded()
	{
		if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.R )
		{
			if( !android.os.Environment.isExternalStorageManager() )
			{
				try
				{
					Intent intent = new Intent(
						Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION );
					intent.setData( android.net.Uri.parse( "package:" + getPackageName() ));
					startActivity( intent );
				}
				catch( Exception ignored ) { /* устройство без этого экрана настроек */ }
			}
		}
		else if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.M )
		{
			requestPermissions( new String[] {
				android.Manifest.permission.READ_EXTERNAL_STORAGE,
				android.Manifest.permission.WRITE_EXTERNAL_STORAGE
			}, 1 );
		}
	}

	private int dp( int value )
	{
		float density = getResources().getDisplayMetrics().density;
		return Math.round( value * density );
	}
}
