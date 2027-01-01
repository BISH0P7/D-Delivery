package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DDeliveryViewModel
import com.example.ui.theme.*

private enum class SignInMethod { GOOGLE, EMAIL, SMS }

@Composable
fun AuthScreen(vm: DDeliveryViewModel) {
    val context = LocalContext.current
    val isLoading by vm.isAuthLoading.collectAsStateWithLifecycle()
    val isSupabaseReady = vm.isSupabaseConfigured
    var method by remember { mutableStateOf(SignInMethod.GOOGLE) }
    var isSignUp by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+263") }
    var password by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    val googleUrl = vm.supabaseAuth.googleOAuthAuthorizeUrl()

    Column(
        modifier = Modifier.fillMaxSize().background(Color.White)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(0.49f).clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
        ) {
            Canvas(Modifier.fillMaxSize().background(SignalOrange)) {
                val w = size.width
                val h = size.height
                val grid = Color(0xFFFF7048)
                for (x in listOf(-.08f, .18f, .58f, .88f, 1.12f)) {
                    drawLine(grid, Offset(w*x, 0f), Offset(w*x, h), 17.dp.toPx())
                }
                for (y in listOf(.22f, .55f, .88f)) {
                    drawLine(grid, Offset(0f, h*y), Offset(w, h*y), 17.dp.toPx())
                }
                val route = Path().apply {
                    moveTo(w*.18f,h*.88f); lineTo(w*.18f,h*.55f); lineTo(w*.59f,h*.55f)
                    lineTo(w*.59f,h*.22f); lineTo(w*.83f,h*.22f)
                }
                drawPath(route, Color(0xFF1B1512), style=Stroke(width=6.dp.toPx(), cap=StrokeCap.Round))
                drawCircle(Color.White, 10.dp.toPx(), Offset(w*.18f,h*.88f))
                drawCircle(Color(0xFF1B1512), 15.dp.toPx(), Offset(w*.83f,h*.22f))
                drawCircle(Color.White, 9.dp.toPx(), Offset(w*.83f,h*.22f))
                drawRoundRect(Color.White, Offset(w*.49f,h*.42f), Size(92.dp.toPx(),92.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()))
                // Parcel mark, drawn directly so the artwork stays crisp at every screen size.
                val bx=w*.49f+23.dp.toPx(); val by=h*.42f+20.dp.toPx()
                val parcel=Path().apply { moveTo(bx+20,by); lineTo(bx+43,by+12); lineTo(bx+43,by+42); lineTo(bx+20,by+54); lineTo(bx-3,by+42); lineTo(bx-3,by+12); close() }
                drawPath(parcel, SignalOrangeDark, style=Stroke(width=3.dp.toPx(), cap=StrokeCap.Round))
                drawLine(SignalOrangeDark,Offset(bx-3,by+12),Offset(bx+20,by+25),3.dp.toPx())
                drawLine(SignalOrangeDark,Offset(bx+43,by+12),Offset(bx+20,by+25),3.dp.toPx())
                drawLine(SignalOrangeDark,Offset(bx+20,by+25),Offset(bx+20,by+54),3.dp.toPx())
            }
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(start=22.dp, top=24.dp),
                color = Color.White, shape = CircleShape
            ) {
                Row(Modifier.padding(start=10.dp,end=15.dp,top=7.dp,bottom=7.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Filled.LocalShipping, null, tint=SignalOrangeDark, modifier=Modifier.size(23.dp))
                    Text("D delivery", color=AsphaltCharcoal, fontWeight=FontWeight.ExtraBold, fontSize=17.sp, fontFamily=OutfitFamily)
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(start=22.dp,bottom=18.dp),
                color = AsphaltCharcoal, shape = RoundedCornerShape(10.dp)
            ) {
                Text("Pickup at your door", modifier=Modifier.padding(horizontal=13.dp,vertical=9.dp), color=Color.White, fontWeight=FontWeight.SemiBold, fontSize=12.sp)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(0.51f).verticalScroll(rememberScrollState()).padding(horizontal=24.dp, vertical=20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (isSignUp) "Get moving with us." else "Send it across town.",
                style = MaterialTheme.typography.displayLarge.copy(fontSize=34.sp,lineHeight=37.sp,letterSpacing=(-1.1).sp),
                color = AsphaltCharcoal
            )
            Text(
                if (isSignUp) "Create an account and make your first delivery simple." else "Book a rider and follow your parcel all the way to the door.",
                style = MaterialTheme.typography.bodyLarge,
                color = CharcoalMuted
            )
            if (method == SignInMethod.GOOGLE) {
                Button(
                    onClick = { if (googleUrl != null) context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(googleUrl))) },
                    enabled = !isLoading && isSupabaseReady && googleUrl != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor=SignalOrangeDark,contentColor=Color.White)
                ) {
                    if (isLoading) CircularProgressIndicator(Modifier.size(19.dp),color=Color.White,strokeWidth=2.dp)
                    else Text("Continue with Google",fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                }
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick={method=SignInMethod.SMS;otpSent=false;otpCode=""},modifier=Modifier.weight(1f).height(52.dp),shape=RoundedCornerShape(14.dp),border=androidx.compose.foundation.BorderStroke(1.dp,SlateOutline)) {
                        Icon(Icons.Filled.PhoneAndroid,null,tint=AsphaltCharcoal,modifier=Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Use phone",color=AsphaltCharcoal,fontWeight=FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick={method=SignInMethod.EMAIL},modifier=Modifier.weight(1f).height(52.dp),shape=RoundedCornerShape(14.dp),border=androidx.compose.foundation.BorderStroke(1.dp,SlateOutline)) {
                        Icon(Icons.Filled.Email,null,tint=AsphaltCharcoal,modifier=Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Use email",color=AsphaltCharcoal,fontWeight=FontWeight.SemiBold)
                    }
                }
            } else {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick={method=SignInMethod.GOOGLE}) { Text("Back to sign-in options",color=SignalOrangeDark) }
                    Spacer(Modifier.weight(1f))
                    Text(if(method==SignInMethod.EMAIL) "EMAIL" else "PHONE",style=MaterialTheme.typography.labelSmall,color=CharcoalMuted)
                }
                if (method==SignInMethod.EMAIL) {
                    if (isSignUp) {
                        OutlinedTextField(value=fullName,onValueChange={fullName=it},label={Text("Full name")},modifier=Modifier.fillMaxWidth().testTag("signup_name_input"),singleLine=true,shape=RoundedCornerShape(12.dp))
                    }
                    OutlinedTextField(value=email,onValueChange={email=it},label={Text("Email address")},leadingIcon={Icon(Icons.Filled.Email,null)},modifier=Modifier.fillMaxWidth().testTag("supabase_email_input"),singleLine=true,shape=RoundedCornerShape(12.dp))
                    OutlinedTextField(value=password,onValueChange={password=it},label={Text("Password")},visualTransformation=if(passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={IconButton(onClick={passwordVisible=!passwordVisible}){Icon(if(passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,null)}},modifier=Modifier.fillMaxWidth().testTag("supabase_password_input"),singleLine=true,shape=RoundedCornerShape(12.dp))
                    Button(onClick={if(isSignUp) vm.signUpWithSupabaseEmail(fullName,email,phone,password) else vm.signInWithSupabaseEmail(email,password)},enabled=!isLoading&&isSupabaseReady,modifier=Modifier.fillMaxWidth().height(52.dp).testTag("supabase_submit_button"),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=SignalOrangeDark)) {
                        if(isLoading) CircularProgressIndicator(Modifier.size(18.dp),color=Color.White,strokeWidth=2.dp) else Text(if(isSignUp) "Create account" else "Sign in",fontWeight=FontWeight.SemiBold)
                    }
                    if(!isSignUp) TextButton(onClick={vm.sendSupabaseRecovery(email)},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Forgot password?",color=SignalOrangeDark)}
                } else {
                    OutlinedTextField(value=phone,onValueChange={phone=it},label={Text("Mobile number")},placeholder={Text("+263 77 123 4567")},modifier=Modifier.fillMaxWidth().testTag("sms_phone_input"),singleLine=true,shape=RoundedCornerShape(12.dp))
                    if(otpSent) OutlinedTextField(value=otpCode,onValueChange={otpCode=it.filter(Char::isDigit).take(8)},label={Text("Verification code")},modifier=Modifier.fillMaxWidth().testTag("sms_otp_input"),singleLine=true,shape=RoundedCornerShape(12.dp))
                    Button(onClick={if(otpSent) vm.verifySupabasePhoneOtp(phone,otpCode) else {vm.sendSupabasePhoneOtp(phone);otpSent=true}},enabled=!isLoading&&isSupabaseReady,modifier=Modifier.fillMaxWidth().height(52.dp).testTag("sms_submit_button"),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=SignalOrangeDark)) {
                        if(isLoading) CircularProgressIndicator(Modifier.size(18.dp),color=Color.White,strokeWidth=2.dp) else Text(if(otpSent) "Verify and continue" else "Send verification code",fontWeight=FontWeight.SemiBold)
                    }
                }
            }
            if (!isSupabaseReady) Text("Sign-in is temporarily unavailable. Please try again later.",style=MaterialTheme.typography.bodySmall,color=CrimsonAlert)
            Row(modifier=Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                Text(if(isSignUp) "Already have an account?" else "Have an account?",style=MaterialTheme.typography.bodyMedium,color=CharcoalMuted)
                TextButton(onClick={isSignUp=!isSignUp;method=SignInMethod.EMAIL;otpSent=false}) { Text(if(isSignUp) "Sign in" else "Create account",color=SignalOrangeDark,fontWeight=FontWeight.SemiBold) }
            }
        }
    }
}
