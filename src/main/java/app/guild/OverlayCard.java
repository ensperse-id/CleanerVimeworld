package app.guild;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

final class OverlayCard extends LinearLayout {
 final LinearLayout header,body;
 final TextView title,status,position,success,errors,action;
 final ImageView icon;
 final View bar;
 final boolean dev;
 private boolean compact;

 OverlayCard(Context c,boolean dev,OnClickListener play,OnClickListener close){
  super(c);
  this.dev=dev;
  setOrientation(VERTICAL);
  setBackground(shape(0xf910203c,0xfa0b1429,18,true));
  setElevation(dp(6));
  setPadding(dp(9),dp(5),dp(9),dp(9));
  LinearLayout top=row();
  addView(top);
  header=row();
  header.setContentDescription("Свернуть или развернуть панель");
  top.addView(header,new LayoutParams(-2,dp(36)));
  icon=new ImageView(c);icon.setImageResource(R.drawable.vime);
  header.addView(icon,dp(27),dp(27));
  title=text("VimeUtilities",14,Color.WHITE);
  title.setPadding(dp(6),0,0,0);
  header.addView(title,dp(133),-2);
  TextView dismiss=text("×",22,0xffa6cfee);
  dismiss.setGravity(Gravity.CENTER);
  dismiss.setContentDescription("Остановить и закрыть");
  dismiss.setOnClickListener(close);
  top.addView(dismiss,dp(36),dp(36));
  body=new LinearLayout(c);body.setOrientation(VERTICAL);
  addView(body,dp(196),-2);
  status=text("",13,0xffabd9ff);
  status.setPadding(dp(3),dp(2),dp(3),dp(7));
  status.setMaxLines(3);status.setEllipsize(TextUtils.TruncateAt.END);
  body.addView(status);
  FrameLayout meter=new FrameLayout(c);
  meter.setBackground(shape(0xff223657,0xff223657,3,false));
  bar=new View(c);bar.setBackground(shape(0xff356afa,0xff52ceff,3,false));
  bar.setPivotX(0);bar.setScaleX(0);
  meter.addView(bar,-1,-1);body.addView(meter,-1,dp(4));
  LinearLayout stats=row();
  position=text("",12,0xffc7d7f0);
  success=text("✓ 0",12,0xff69e4bc);
  errors=text("! 0",12,0xffffbf72);
  for(TextView v:new TextView[]{position,success,errors}){
   v.setGravity(Gravity.CENTER);stats.addView(v,new LayoutParams(0,dp(28),1));
  }
  body.addView(stats);
  if(dev){meter.setVisibility(GONE);stats.setVisibility(GONE);}
  action=text(dev?"/api dev":"Старт",15,Color.WHITE);
  action.setGravity(Gravity.CENTER);
  action.setOnClickListener(play);paintAction(false);
  body.addView(action,-1,dp(42));
  header.setOnClickListener(v->collapse(!compact));
 }
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 private LinearLayout row(){
  LinearLayout l=new LinearLayout(getContext());l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 private TextView text(String value,int sp,int color){
  TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setTextColor(color);
  t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  t.setIncludeFontPadding(false);return t;
 }
 private GradientDrawable shape(int a,int b,int radius,boolean border){
  GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
  d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),0xff385575);return d;
 }
 private void paintAction(boolean stop){
  action.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),
    stop?shape(0xffbd385b,0xffe55560,12,false):shape(0xff3165ed,0xff209af1,12,false),null));
 }
 void running(){action.setText("Стоп");paintAction(true);}
 void progress(int index,int total,int ok,int missed){
  position.setText(index+" / "+total);
  success.setText("✓ "+ok);success.setContentDescription("Исключено "+ok);
  errors.setText("! "+missed);errors.setContentDescription("Ошибок и пропусков "+missed);
  bar.animate().scaleX(total==0?0:Math.min(1f,(float)index/total)).setDuration(180).start();
 }
 void result(String reason,OnClickListener dismiss){
  collapse(false);
  status.setMaxLines(8);
  status.setTextColor("Завершено".equals(reason)?0xff69e4bc:0xffffcb8a);
  status.setText(reason);action.setEnabled(true);
  action.setText("Закрыть");action.setOnClickListener(dismiss);paintAction(false);
 }
 private void collapse(boolean hide){
  compact=hide;
  title.setVisibility(hide?GONE:VISIBLE);
  body.setVisibility(hide?GONE:VISIBLE);
  if(!hide){body.setAlpha(0f);body.animate().alpha(1f).setDuration(150).start();}
 }
}
