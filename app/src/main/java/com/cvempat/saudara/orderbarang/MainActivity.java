package com.cvempat.saudara.orderbarang;

import android.app.*;
import android.os.Bundle;
import android.os.Handler;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final String[] CATEGORIES = {"Pasir","Karungan","Kaleng","Freshpack","Pouch","Creamy","Aksesoris","Shampoo","Susu","Obat/Vitamin","Burung","Ikan"};
    private final ArrayList<Product> products = new ArrayList<>();
    private final LinkedHashMap<String, BasketItem> basket = new LinkedHashMap<>();
    private LinearLayout root;
    private String branch = "";
    private String currentCategory = "";
    private EditText searchBox;
    private EditText noteBox;
    private Button cartButton;
    private DB db;
    private long activeDraftId = -1;
    private String activeDraftNote = "";
    private final int ink = Color.rgb(32, 42, 55);
    private final int green = Color.rgb(27, 132, 91);
    private long lastBackPressedAt = 0L;
    private boolean homeScreenVisible = false;

    static class Product {
        String category, code, name, type, unit1, unit2, ratio2, unit3, searchName, searchCode;
        Product(String[] a) { category=a[0]; code=a[1]; name=a[2]; type=a[3]; unit1=a[4]; unit2=a[5]; ratio2=a[6]; unit3=a[7]; searchName=name.toLowerCase(Locale.ROOT); searchCode=code.toLowerCase(Locale.ROOT); }
        String unitLabel() { return unit1 == null ? "" : unit1; }
    }
    static class BasketItem {
        Product p; int qty; String unit;
        BasketItem(Product p, int q, String u) { this.p=p; qty=q; unit=u; }
    }
    static class Order {
        long id; String number, created, note, json;
        Order(long i,String n,String c,String no,String j){id=i;number=n;created=c;note=no;json=j;}
    }
    static class Draft {
        long id; String created, updated, note, json;
        Draft(long i,String c,String u,String no,String j){id=i;created=c;updated=u;note=no;json=j;}
    }

    @Override public void onBackPressed() {
        if (!homeScreenVisible) {
            lastBackPressedAt = 0L;
            showHome();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackPressedAt < 2000L) {
            super.onBackPressed();
            return;
        }
        lastBackPressedAt = now;
        toast("Tekan tombol kembali sekali lagi untuk keluar");
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(ink); getWindow().setNavigationBarColor(ink);
        db = new DB(this);
        branch = getSharedPreferences("order",MODE_PRIVATE).getString("branch","");
        loadCatalog();
        if (branch.trim().isEmpty()) askBranch(true); else showHome();
    }

    private void loadCatalog() {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(getAssets().open("catalog.csv"), "UTF-8"))) {
            String line; boolean first=true;
            while ((line=br.readLine())!=null) {
                if(first){first=false;continue;}
                List<String> c=parseCsv(line); if(c.size()<8) continue;
                products.add(new Product(c.subList(0,8).toArray(new String[0])));
            }
        } catch(Exception e) { toast("Katalog belum dapat dibaca: "+e.getMessage()); }
    }
    private List<String> parseCsv(String line) {
        ArrayList<String> out=new ArrayList<>(); StringBuilder b=new StringBuilder(); boolean q=false;
        for(int i=0;i<line.length();i++){char ch=line.charAt(i); if(ch=='"'){if(q&&i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}else q=!q;}else if(ch==','&&!q){out.add(b.toString());b.setLength(0);}else b.append(ch);} out.add(b.toString()); return out;
    }

    private void base(String title) {
        homeScreenVisible = false;
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(247,249,251));
        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setPadding(18,15,18,15); header.setBackgroundColor(ink);
        TextView t=text(title,20,Color.WHITE,true); header.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        TextView br=text(branch,12,Color.rgb(215,225,235),false); header.addView(br);
        root.addView(header);
        ScrollView sc=new ScrollView(this); sc.setFillViewport(true); LinearLayout content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(16,14,16,24); sc.addView(content); root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root); screen=content;
    }
    private LinearLayout screen;
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,1);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void gap(LinearLayout box,int h){View v=new View(this);box.addView(v,lp(1,h));}
    private Button button(String label,Runnable r){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->r.run());return b;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}

    private void showHome(){base("ORDER BARANG PET SHOP");homeScreenVisible=true;lastBackPressedAt=0L;
        TextView welcome=text("Cabang: "+branch,18,ink,true);screen.addView(welcome);gap(screen,8);
        TextView info=text("Pemesanan stok barang • Tanpa harga • Bisa digunakan offline",13,Color.DKGRAY,false);screen.addView(info);gap(screen,18);
        screen.addView(button("＋  BUAT PESANAN BARU · PILIH KATEGORI",this::startNewOrder));
        screen.addView(button("⌕  CARI BARANG · SEMUA KATEGORI",()->{currentCategory="";showProductList(true);}));
        screen.addView(button("▤  DRAFT PESANAN ("+db.draftCount()+")",this::showDrafts));
        screen.addView(button("▤  RIWAYAT PESANAN",this::showHistory));
        screen.addView(button("▦  LIHAT SELURUH KATALOG",()->{currentCategory="";showProductList(true);}));
        screen.addView(button("⚙  PENGATURAN CABANG",()->askBranch(false)));
        gap(screen,20);
        TextView stat=text("Katalog tersedia saat ini: "+products.size()+" barang",13,Color.GRAY,false);screen.addView(stat);
        TextView missing=text("Catatan: data katalog 6 kategori lainnya masih menunggu pelengkapan.",12,Color.GRAY,false);screen.addView(missing);
    }
    private void startNewOrder(){basket.clear();activeDraftId=-1;activeDraftNote="";showCategories();}
    private void openCategoriesFromBasket(){if(noteBox!=null)activeDraftNote=noteBox.getText().toString().trim();showCategories();}
    private void askBranch(boolean first){
        EditText input=new EditText(this); input.setSingleLine(true); input.setHint("Contoh: Cabang Surabaya"); input.setText(branch);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(first?"Nama Cabang":"Ubah Nama Cabang")
            .setMessage("Masukkan nama cabang. Nama ini akan dicantumkan pada setiap pesanan.").setView(input).setCancelable(!first)
            .setPositiveButton("Simpan",(d,w)->{String v=input.getText().toString().trim();if(v.isEmpty()){toast("Nama cabang wajib diisi");askBranch(first);return;}branch=v;getSharedPreferences("order",MODE_PRIVATE).edit().putString("branch",branch).apply();showHome();});
        if(!first) builder.setNegativeButton("Batal",(d,w)->showHome());
        builder.show();
    }
    private int basketQuantity(){int total=0;for(BasketItem item:basket.values())total+=item.qty;return total;}
    private String basketLabel(){return "LIHAT KERANJANG ("+basketQuantity()+")";}
    private String basketKey(Product p,String unit){return p.code+"|"+unit;}
    private ArrayList<String> productUnits(Product p){
        ArrayList<String> units=new ArrayList<>();
        if(p.unit1!=null&&!p.unit1.trim().isEmpty())units.add(p.unit1.trim());
        if(p.unit2!=null&&!p.unit2.trim().isEmpty()&&!units.contains(p.unit2.trim()))units.add(p.unit2.trim());
        if(p.unit3!=null&&!p.unit3.trim().isEmpty()&&!units.contains(p.unit3.trim()))units.add(p.unit3.trim());
        if(units.isEmpty())units.add("Unit");
        return units;
    }

    private void showCategories(){base("PILIH KATEGORI");screen.addView(text("Pilih kategori, lalu cari barang berdasarkan nama atau kode.",14,Color.DKGRAY,false));gap(screen,8);
        for(String cat:CATEGORIES){long count=0;for(Product p:products)if(p.category.equals(cat))count++;
            Button b=button(cat+"   ·   "+count+" barang",()->{currentCategory=cat;showProductList(false);});screen.addView(b);}
        cartButton=button(basketLabel(),this::showBasket);screen.addView(cartButton);screen.addView(button("KEMBALI",this::showHome));
    }
    private void showProductList(boolean all){base(all?"CARI BARANG SEMUA KATEGORI":currentCategory.toUpperCase(Locale.ROOT));
        searchBox=new EditText(this);searchBox.setSingleLine(true);searchBox.setHint("Cari nama barang atau kode...");searchBox.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search,0,0,0);screen.addView(searchBox);
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
        ScrollView listScroll=new ScrollView(this);
        listScroll.setFillViewport(false);
        listScroll.setVerticalScrollBarEnabled(true);
        listScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,(int)(360*getResources().getDisplayMetrics().density)));
        listScroll.addView(list);
        listScroll.setOnTouchListener((v,event)->{
            if(event.getAction()==MotionEvent.ACTION_DOWN)screen.getParent().requestDisallowInterceptTouchEvent(true);
            else if(event.getAction()==MotionEvent.ACTION_UP||event.getAction()==MotionEvent.ACTION_CANCEL)screen.getParent().requestDisallowInterceptTouchEvent(false);
            return false;
        });
        screen.addView(listScroll);
        Handler searchHandler=new Handler();
        Runnable render=()->{list.removeAllViews();String q=searchBox.getText().toString().toLowerCase(Locale.ROOT).trim();int shown=0;
            if(all&&q.length()<2){list.addView(text("Ketik minimal 2 huruf atau angka untuk mencari di semua kategori.",14,Color.GRAY,false));return;}
            for(Product p:products){if(!all&&!p.category.equals(currentCategory))continue;if(!q.isEmpty()&&!p.searchName.contains(q)&&!p.searchCode.contains(q))continue;
                LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,10,0,10);
                LinearLayout desc=new LinearLayout(this);desc.setOrientation(LinearLayout.VERTICAL);desc.addView(text(p.name,14,ink,true));if(all)desc.addView(text(p.category,11,green,true));desc.addView(text(p.code+"  •  "+p.type+"  •  "+p.unit1+(p.unit2.isEmpty()?"":" / "+p.unit2)+(p.ratio2.isEmpty()?"":"  •  Rasio: "+p.ratio2)+(p.unit3.isEmpty()?"":" / "+p.unit3),11,Color.GRAY,false));
                row.addView(desc,new LinearLayout.LayoutParams(0,-2,1));Button add=button("TAMBAH",()->addProduct(p));row.addView(add);list.addView(row);View line=new View(this);line.setBackgroundColor(0xFFE1E5E9);list.addView(line,lp(-1,1));shown++;}
            if(shown==0)list.addView(text("Tidak ada barang yang cocok.",14,Color.GRAY,false));};
        final Runnable[] pendingSearch={null};
        searchBox.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){
            if(pendingSearch[0]!=null)searchHandler.removeCallbacks(pendingSearch[0]);
            pendingSearch[0]=render;
            if(all)searchHandler.postDelayed(render,220);else render.run();
        }public void afterTextChanged(android.text.Editable e){}});
        render.run();
        gap(screen,10);cartButton=button(basketLabel(),this::showBasket);screen.addView(cartButton);screen.addView(button("KEMBALI KE KATEGORI",showBackCategories()));
    }
    private Runnable showBackCategories(){return this::showCategories;}
    private void addProduct(Product p){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(8,4,8,0);
        TextView unitTitle=text("Pilih satuan",13,ink,true);form.addView(unitTitle);
        ArrayList<String> units=productUnits(p);
        Spinner unitSpinner=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,units);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        unitSpinner.setAdapter(adapter);form.addView(unitSpinner);
        TextView qtyTitle=text("Jumlah",13,ink,true);form.addView(qtyTitle);
        EditText q=new EditText(this);q.setInputType(InputType.TYPE_CLASS_NUMBER);q.setSingleLine(true);q.setText("1");q.setHint("Masukkan jumlah");form.addView(q);
        new AlertDialog.Builder(this).setTitle("Tambah: "+p.name).setView(form).setPositiveButton("Tambahkan",(d,w)->{
            try{
                int n=Integer.parseInt(q.getText().toString().trim());
                if(n<=0)throw new Exception();
                String unit=String.valueOf(unitSpinner.getSelectedItem());
                String key=basketKey(p,unit);
                BasketItem old=basket.get(key);
                if(old==null)basket.put(key,new BasketItem(p,n,unit));else old.qty+=n;
                if(cartButton!=null)cartButton.setText(basketLabel());
                toast("Barang ditambahkan: "+n+" "+unit);
            }catch(Exception e){toast("Jumlah harus berupa angka lebih dari 0");}
        }).setNegativeButton("Batal",null).show();
    }

    private void showBasket(){
        homeScreenVisible = false;
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(247,249,251));
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(18,15,18,15);
        header.setBackgroundColor(ink);
        TextView title=text("KERANJANG PESANAN",20,Color.WHITE,true);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(text(branch,12,Color.rgb(215,225,235),false));
        root.addView(header);
        setContentView(root);
        screen=new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setPadding(16,10,16,4);
        root.addView(screen,new LinearLayout.LayoutParams(-1,0,1));
        if(basket.isEmpty()){
            screen.addView(text("Belum ada barang dalam keranjang.",15,Color.GRAY,false),new LinearLayout.LayoutParams(-1,0,1));
            root.addView(button("PILIH BARANG",this::showCategories));
            root.addView(button("BERANDA",this::showHome));
            return;
        }
        int count=0;for(BasketItem i:basket.values())count+=i.qty;
        screen.addView(text(basket.size()+" jenis barang • Total kuantitas "+count,14,Color.DKGRAY,true));
        gap(screen,5);
        ScrollView listScroll=new ScrollView(this);
        listScroll.setFillViewport(false);
        LinearLayout listContent=new LinearLayout(this);
        listContent.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(listContent);
        for(BasketItem item:new ArrayList<>(basket.values())){
            LinearLayout row=new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0,6,0,6);
            row.addView(text(item.p.category+" · "+item.p.name,14,ink,true));
            row.addView(text(item.p.code+" · Satuan: "+item.unit,11,Color.GRAY,false));
            LinearLayout controls=new LinearLayout(this);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            TextView qty=text("Jumlah: "+item.qty+" "+item.unit,14,ink,true);
            controls.addView(qty,new LinearLayout.LayoutParams(0,-2,1));
            controls.addView(button("−",()->{item.qty--;if(item.qty<=0)basket.remove(basketKey(item.p,item.unit));showBasket();}));
            controls.addView(button("+",()->{item.qty++;showBasket();}));
            controls.addView(button("Hapus",()->{basket.remove(basketKey(item.p,item.unit));showBasket();}));
            row.addView(controls);
            listContent.addView(row);
            View line=new View(this);line.setBackgroundColor(0xFFE1E5E9);
            listContent.addView(line,lp(-1,1));
        }
        screen.addView(listScroll,new LinearLayout.LayoutParams(-1,0,1));
        noteBox=new EditText(this);
        noteBox.setHint("Catatan pesanan (opsional)");
        noteBox.setSingleLine(true);
        noteBox.setTextSize(14);
        noteBox.setText(activeDraftNote);
        screen.addView(noteBox,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout actions=new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setPadding(12,2,12,8);
        actions.setBackgroundColor(Color.rgb(247,249,251));
        actions.addView(button("＋ TAMBAH BARANG LAGI",this::openCategoriesFromBasket));
        actions.addView(button(activeDraftId==-1?"SIMPAN SEBAGAI DRAFT":"SIMPAN PERUBAHAN DRAFT",()->saveCurrentDraft(noteBox.getText().toString().trim())));
        actions.addView(button("KONFIRMASI & SIMPAN PESANAN",()->confirmOrder(noteBox.getText().toString().trim())));
        actions.addView(button("KEMBALI",this::showHome));
        root.addView(actions,new LinearLayout.LayoutParams(-1,-2));
    }
    
private void confirmOrder(String note){if(basket.isEmpty()){toast("Keranjang masih kosong");return;}new AlertDialog.Builder(this).setTitle("Konfirmasi pesanan").setMessage("Pesanan akan disimpan di perangkat dan siap dibagikan ke WhatsApp. Lanjutkan?").setNegativeButton("Periksa lagi",null).setPositiveButton("Konfirmasi",(d,w)->{try{String date=new SimpleDateFormat("yyyyMMdd",Locale.US).format(new Date());String counterKey="counter_"+date;int seq=getSharedPreferences("order",MODE_PRIVATE).getInt(counterKey,0)+1;getSharedPreferences("order",MODE_PRIVATE).edit().putInt(counterKey,seq).apply();String no=String.format(Locale.US,"ORD-%s-%03d",date,seq);String now=new SimpleDateFormat("dd-MM-yyyy HH:mm",new Locale("id","ID")).format(new Date());JSONArray arr=new JSONArray();for(BasketItem it:basket.values()){JSONObject o=new JSONObject();o.put("category",it.p.category);o.put("code",it.p.code);o.put("name",it.p.name);o.put("unit",it.unit);o.put("qty",it.qty);arr.put(o);}long id=db.insert(no,now,note,arr.toString(),basket.size());if(activeDraftId!=-1)db.deleteDraft(activeDraftId);activeDraftId=-1;activeDraftNote="";basket.clear();showSavedOrder(new Order(id,no,now,note,arr.toString()));}catch(Exception e){toast("Gagal menyimpan: "+e.getMessage());}}).show();}
    private String orderText(Order o){
        StringBuilder b=new StringBuilder();
        try{
            JSONArray a=new JSONArray(o.json);
            for(String cat:CATEGORIES){
                ArrayList<JSONObject> items=new ArrayList<>();
                for(int i=0;i<a.length();i++){
                    JSONObject x=a.getJSONObject(i);
                    if(cat.equals(x.optString("category")))items.add(x);
                }
                Collections.sort(items,(x,y)->x.optString("name").compareToIgnoreCase(y.optString("name")));
                if(!items.isEmpty()){
                    if(b.length()>0)b.append("\n\n");
                    b.append(cat.toUpperCase(Locale.ROOT)).append("\n");
                    for(JSONObject x:items){
                        b.append("• ").append(x.optString("name"))
                         .append("  |  Jumlah: ").append(x.optInt("qty"))
                         .append(" ").append(x.optString("unit")).append("\n");
                    }
                }
            }
        }catch(Exception ignored){}
        return b.toString().trim();
    }
    private int itemCount(String json){try{return new JSONArray(json).length();}catch(Exception e){return 0;}}
    private void showSavedOrder(Order o){base("PESANAN TERSIMPAN");screen.addView(text("Pesanan berhasil disimpan.",17,green,true));gap(screen,8);screen.addView(text("Kirim sebagai gambar agar bisa langsung dibuka di WhatsApp.",14,Color.DKGRAY,false));gap(screen,12);screen.addView(button("BAGIKAN PESANAN VIA WHATSAPP",()->shareImages(o)));screen.addView(button("PILIH FORMAT PDF (CADANGAN)",()->sharePdf(o)));screen.addView(button("KEMBALI KE BERANDA",this::showHome));}
    private void shareImages(Order o){
        ArrayList<Uri> uris=new ArrayList<>();
        try{
            File dir=new File(getExternalCacheDir(),"orders");if(!dir.exists())dir.mkdirs();
            JSONArray data=new JSONArray(o.json);
            ArrayList<JSONObject> items=new ArrayList<>();
            ArrayList<String> categories=new ArrayList<>();
            for(String cat:CATEGORIES){
                ArrayList<JSONObject> group=new ArrayList<>();
                for(int i=0;i<data.length();i++){
                    JSONObject x=data.getJSONObject(i);
                    if(cat.equals(x.optString("category")))group.add(x);
                }
                Collections.sort(group,(x,y)->x.optString("name").compareToIgnoreCase(y.optString("name")));
                for(JSONObject x:group){items.add(x);categories.add(cat);}
            }
            int index=0,pageNo=1;
            while(index<items.size()){
                Bitmap bitmap=Bitmap.createBitmap(1600,2400,Bitmap.Config.ARGB_8888);
                Canvas c=new Canvas(bitmap);c.drawColor(Color.WHITE);
                Paint title=new Paint(Paint.ANTI_ALIAS_FLAG);title.setColor(ink);title.setTextSize(54);title.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                Paint meta=new Paint(Paint.ANTI_ALIAS_FLAG);meta.setColor(Color.DKGRAY);meta.setTextSize(32);
                Paint body=new Paint(Paint.ANTI_ALIAS_FLAG);body.setColor(Color.rgb(35,43,51));body.setTextSize(32);
                Paint quantityPaint=new Paint(Paint.ANTI_ALIAS_FLAG);quantityPaint.setColor(Color.rgb(20,105,75));quantityPaint.setTextSize(32);quantityPaint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                Paint heading=new Paint(Paint.ANTI_ALIAS_FLAG);heading.setColor(green);heading.setTextSize(32);heading.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                Paint rule=new Paint(Paint.ANTI_ALIAS_FLAG);rule.setColor(Color.rgb(215,223,220));rule.setStrokeWidth(3);
                Paint band=new Paint(Paint.ANTI_ALIAS_FLAG);band.setColor(Color.rgb(238,244,241));
                Paint footer=new Paint(Paint.ANTI_ALIAS_FLAG);footer.setColor(Color.GRAY);footer.setTextSize(29);
                c.drawText("PESANAN BARANG",90,105,title);
                c.drawText("Cabang: "+branch,90,165,meta);
                c.drawText("No: "+o.number+"   |   "+o.created,90,215,meta);
                c.drawLine(90,260,1510,260,rule);
                int y=335,itemsOnPage=0;
                String lastCategory="";
                while(index<items.size() && itemsOnPage<40){
                    JSONObject item=items.get(index);
                    String cat=categories.get(index);
                    String name="• "+item.optString("name");
                    String quantity=item.optInt("qty")+" "+item.optString("unit");
                    ArrayList<String> wrapped=new ArrayList<>();
                    String remaining=name;
                    while(!remaining.isEmpty()){
                        int count=body.breakText(remaining,true,1010,null);
                        if(count<=0)count=1;
                        wrapped.add(remaining.substring(0,count));
                        remaining=remaining.substring(count).trim();
                    }
                    int needed=(cat.equals(lastCategory)?0:96)+wrapped.size()*39+10;
                    if(itemsOnPage>0 && y+needed>2260)break;
                    if(!cat.equals(lastCategory)){
                        y+=18;
                        c.drawRoundRect(90,y-42,1510,y+18,14,14,band);
                        c.drawText(cat.toUpperCase(Locale.ROOT),115,y,heading);
                        y+=78;
                        lastCategory=cat;
                    }
                    float rowTop=y-29;
                    float rowBottom=y+10+(wrapped.size()-1)*39;
                    if(itemsOnPage%2==1){
                        Paint alternateRow=new Paint(Paint.ANTI_ALIAS_FLAG);
                        alternateRow.setColor(Color.rgb(242,246,248));
                        c.drawRoundRect(96,rowTop,1504,rowBottom,8,8,alternateRow);
                    }
                    for(int lineIndex=0;lineIndex<wrapped.size();lineIndex++){
                        c.drawText(wrapped.get(lineIndex),112,y,body);
                        if(lineIndex==0){
                            float quantityWidth=quantityPaint.measureText(quantity);
                            c.drawText(quantity,1490-quantityWidth,y,quantityPaint);
                        }
                        y+=39;
                    }
                    y+=10;
                    c.drawLine(105,y-3,1495,y-3,rule);
                    index++;itemsOnPage++;
                }
                c.drawText("Halaman "+pageNo+"  •  "+itemsOnPage+" barang",1190,2345,footer);
                File imageFile=new File(dir,o.number+"-halaman-"+pageNo+".jpg");
                try(FileOutputStream out=new FileOutputStream(imageFile)){bitmap.compress(Bitmap.CompressFormat.JPEG,96,out);}
                bitmap.recycle();
                uris.add(FileProvider.getUriForFile(this,getPackageName()+".fileprovider",imageFile));
                pageNo++;
            }
            Intent send=new Intent(Intent.ACTION_SEND_MULTIPLE);
            send.setType("*/*");
            send.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send,"Bagikan gambar pesanan sebagai dokumen"));
        }catch(Exception e){toast("Gagal membuat gambar pesanan: "+e.getMessage());}
    }
    private void shareText(Order o){Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,orderText(o));startActivity(Intent.createChooser(i,"Kirim pesanan"));}
    private void sharePdf(Order o){
        PdfDocument pdf=null;
        try {
            File dir=new File(getExternalCacheDir(),"orders"); if(!dir.exists())dir.mkdirs();
            File f=new File(dir,o.number+".pdf");
            pdf=new PdfDocument();
            String[] lines=orderText(o).split("\n");
            int pageNumber=1;
            int index=0;
            String carry="";
            PdfDocument.Page page=null;
            Canvas canvas=null;
            Paint body=new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint quantityPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint heading=new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint title=new Paint(Paint.ANTI_ALIAS_FLAG);
            body.setColor(Color.rgb(45,55,65)); body.setTextSize(12f); body.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            quantityPaint.setColor(Color.rgb(27,105,78)); quantityPaint.setTextSize(13.5f); quantityPaint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            heading.setColor(Color.rgb(27,105,78)); heading.setTextSize(13); heading.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            title.setColor(Color.rgb(32,42,55)); title.setTextSize(18); title.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            int y=0;
            while(index<lines.length || !carry.isEmpty()){
                PdfDocument.PageInfo pi=new PdfDocument.PageInfo.Builder(595,842,pageNumber).create();
                page=pdf.startPage(pi); canvas=page.getCanvas();
                canvas.drawText("RINCIAN PESANAN BARANG",42,48,title);
                Paint small=new Paint(Paint.ANTI_ALIAS_FLAG);small.setColor(Color.GRAY);small.setTextSize(9);
                canvas.drawText("Daftar barang dikelompokkan berdasarkan kategori",42,66,small);
                Paint rule=new Paint(Paint.ANTI_ALIAS_FLAG);rule.setColor(Color.rgb(220,226,230));rule.setStrokeWidth(1);
                canvas.drawLine(42,80,553,80,rule);
                y=108;
                while((index<lines.length || !carry.isEmpty()) && y<790){
                    String line;
                    if(!carry.isEmpty()){line=carry;carry="";}else{line=lines[index++];}
                    if(line.trim().isEmpty()){y+=7;continue;}
                    boolean isCategory=!line.startsWith("• ");
                    if(isCategory){
                        y+=5;
                        Paint band=new Paint(Paint.ANTI_ALIAS_FLAG);band.setColor(Color.rgb(238,244,241));
                        canvas.drawRoundRect(42,y-15,553,y+5,4,4,band);
                        canvas.drawText(line,52,y,heading);
                        y+=20;
                    }else{
                        String itemLine=line.startsWith("• ") ? line.substring(2) : line;
                        String[] parts=itemLine.split("  \\|  Jumlah: ",2);
                        String itemName=parts[0].trim();
                        String quantity=parts.length>1 ? parts[1].trim() : "";
                        ArrayList<String> nameLines=new ArrayList<>();
                        String remaining=itemName;
                        while(!remaining.isEmpty()){
                            int count=body.breakText(remaining,true,350,null);
                            if(count<=0)count=1;
                            nameLines.add(remaining.substring(0,count));
                            remaining=remaining.substring(count).trim();
                        }
                        int rowHeight=Math.max(1,nameLines.size())*18;
                        if(y+rowHeight>790){
                            carry=line;
                            break;
                        }
                        for(int n=0;n<nameLines.size();n++){
                            canvas.drawText(nameLines.get(n),52,y,body);
                            if(n==0 && !quantity.isEmpty())canvas.drawText(quantity,425,y,quantityPaint);
                            y+=18;
                        }
                        y+=4;
                    }
                }
                pdf.finishPage(page);page=null;pageNumber++;
            }
            try(FileOutputStream fos=new FileOutputStream(f)){pdf.writeTo(fos);}
            pdf.close();pdf=null;
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".fileprovider",f);
            Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");i.putExtra(Intent.EXTRA_STREAM,uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Kirim PDF pesanan"));
        } catch(Exception e){if(pdf!=null)pdf.close();toast("Gagal membuat PDF: "+e.getMessage());}
    }

    private String basketJson(){
        JSONArray arr=new JSONArray();
        try{for(BasketItem it:basket.values()){JSONObject o=new JSONObject();o.put("category",it.p.category);o.put("code",it.p.code);o.put("name",it.p.name);o.put("unit",it.unit);o.put("qty",it.qty);arr.put(o);}}catch(Exception ignored){}
        return arr.toString();
    }
    private void saveCurrentDraft(String note){
        if(basket.isEmpty()){toast("Keranjang masih kosong");return;}
        String now=new SimpleDateFormat("dd-MM-yyyy HH:mm",new Locale("id","ID")).format(new Date());
        String json=basketJson();
        activeDraftNote=note;
        if(activeDraftId==-1)activeDraftId=db.insertDraft(now,note,json,basket.size());
        else db.updateDraft(activeDraftId,now,note,json,basket.size());
        toast("Draft berhasil disimpan");
        showDrafts();
    }
    private Product findProduct(String code){for(Product p:products)if(p.code.equals(code))return p;return null;}
    private boolean loadDraftToBasket(Draft d){
        try{
            JSONArray a=new JSONArray(d.json);basket.clear();
            for(int i=0;i<a.length();i++){
                JSONObject x=a.getJSONObject(i);Product p=findProduct(x.optString("code"));
                if(p==null)continue;
                String unit=x.optString("unit",p.unit1);int qty=x.optInt("qty",0);
                if(qty>0)basket.put(basketKey(p,unit),new BasketItem(p,qty,unit));
            }
            activeDraftId=d.id;activeDraftNote=d.note;
            return !basket.isEmpty();
        }catch(Exception e){toast("Draft tidak dapat dibuka: "+e.getMessage());return false;}
    }
    private void showDrafts(){
        base("DRAFT PESANAN");
        List<Draft> drafts=db.allDrafts();
        if(drafts.isEmpty())screen.addView(text("Belum ada draft. Tambahkan barang lalu pilih SIMPAN SEBAGAI DRAFT.",14,Color.GRAY,false));
        for(Draft d:drafts){
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(0,10,0,10);
            card.addView(text("Draft #"+d.id,16,ink,true));
            card.addView(text("Dibuat: "+d.created+" · Diperbarui: "+d.updated,12,Color.GRAY,false));
            card.addView(text(itemCount(d.json)+" jenis barang · "+draftQuantity(d.json)+" total kuantitas",13,Color.DKGRAY,true));
            if(!d.note.trim().isEmpty())card.addView(text("Catatan: "+d.note,12,Color.GRAY,false));
            LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.addView(button("EDIT",()->{if(loadDraftToBasket(d))showBasket();else toast("Isi draft tidak ditemukan di katalog");}),new LinearLayout.LayoutParams(0,-2,1));
            actions.addView(button("KONFIRMASI",()->{if(loadDraftToBasket(d))confirmOrder(d.note);else toast("Isi draft tidak ditemukan di katalog");}),new LinearLayout.LayoutParams(0,-2,1));
            actions.addView(button("HAPUS",()->confirmDeleteDraft(d)),new LinearLayout.LayoutParams(0,-2,1));
            card.addView(actions);screen.addView(card);
            View line=new View(this);line.setBackgroundColor(0xFFE1E5E9);screen.addView(line,lp(-1,1));
        }
        screen.addView(button("KEMBALI KE BERANDA",this::showHome));
    }
    private int draftQuantity(String json){int total=0;try{JSONArray a=new JSONArray(json);for(int i=0;i<a.length();i++)total+=a.getJSONObject(i).optInt("qty");}catch(Exception ignored){}return total;}
    private void confirmDeleteDraft(Draft d){
        new AlertDialog.Builder(this).setTitle("Hapus draft?").setMessage("Draft #"+d.id+" akan dihapus permanen.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(dialog,which)->{db.deleteDraft(d.id);if(activeDraftId==d.id){activeDraftId=-1;activeDraftNote="";basket.clear();}toast("Draft dihapus");showDrafts();}).show();
    }
    private void showHistory(){base("RIWAYAT PESANAN");List<Order> orders=db.all();if(orders.isEmpty())screen.addView(text("Belum ada riwayat pesanan.",14,Color.GRAY,false));for(Order o:orders){LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(0,10,0,10);card.addView(text(o.number,15,ink,true));card.addView(text(o.created+" · "+itemCount(o.json)+" jenis barang",12,Color.GRAY,false));LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);actions.addView(button("LIHAT / BAGIKAN",()->showSavedOrder(o)),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("HAPUS",()->confirmDeleteOrder(o)),new LinearLayout.LayoutParams(0,-2,1));card.addView(actions);screen.addView(card);View line=new View(this);line.setBackgroundColor(0xFFE1E5E9);screen.addView(line,lp(-1,1));}if(!orders.isEmpty()){gap(screen,8);screen.addView(button("HAPUS SEMUA RIWAYAT",this::confirmDeleteAll));}screen.addView(button("KEMBALI",this::showHome));}
    private void confirmDeleteOrder(Order o){new AlertDialog.Builder(this).setTitle("Hapus pesanan?").setMessage("Riwayat "+o.number+" akan dihapus dari perangkat ini. Tindakan ini tidak dapat dibatalkan.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{db.delete(o.id);toast("Riwayat "+o.number+" dihapus");showHistory();}).show();}
    private void confirmDeleteAll(){new AlertDialog.Builder(this).setTitle("Hapus semua riwayat?").setMessage("Semua riwayat pesanan di perangkat cabang ini akan dihapus. Tindakan ini tidak dapat dibatalkan.").setNegativeButton("Batal",null).setPositiveButton("Hapus semua",(d,w)->{db.deleteAll();toast("Semua riwayat pesanan dihapus");showHistory();}).show();}

    private class DB extends SQLiteOpenHelper {
        DB(Context c){super(c,"order_barang.db",null,2);}
        public void onCreate(SQLiteDatabase d){
            d.execSQL("CREATE TABLE orders(id INTEGER PRIMARY KEY AUTOINCREMENT, number TEXT, created TEXT, note TEXT, items TEXT, item_count INTEGER)");
            d.execSQL("CREATE TABLE drafts(id INTEGER PRIMARY KEY AUTOINCREMENT, created TEXT, updated TEXT, note TEXT, items TEXT, item_count INTEGER)");
        }
        public void onUpgrade(SQLiteDatabase d,int oldVersion,int newVersion){
            if(oldVersion<2)d.execSQL("CREATE TABLE IF NOT EXISTS drafts(id INTEGER PRIMARY KEY AUTOINCREMENT, created TEXT, updated TEXT, note TEXT, items TEXT, item_count INTEGER)");
        }
        long insert(String no,String date,String note,String items,int count){ContentValues v=new ContentValues();v.put("number",no);v.put("created",date);v.put("note",note);v.put("items",items);v.put("item_count",count);return getWritableDatabase().insert("orders",null,v);}
        List<Order> all(){ArrayList<Order> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,number,created,note,items FROM orders ORDER BY id DESC",null)){while(c.moveToNext())a.add(new Order(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4)));}return a;}
        void delete(long id){getWritableDatabase().delete("orders","id=?",new String[]{String.valueOf(id)});}
        void deleteAll(){getWritableDatabase().delete("orders",null,null);}
        long insertDraft(String date,String note,String items,int count){
            ContentValues v=new ContentValues();v.put("created",date);v.put("updated",date);v.put("note",note);v.put("items",items);v.put("item_count",count);
            return getWritableDatabase().insert("drafts",null,v);
        }
        void updateDraft(long id,String date,String note,String items,int count){
            ContentValues v=new ContentValues();v.put("updated",date);v.put("note",note);v.put("items",items);v.put("item_count",count);
            getWritableDatabase().update("drafts",v,"id=?",new String[]{String.valueOf(id)});
        }
        Draft getDraft(long id){
            try(Cursor c=getReadableDatabase().rawQuery("SELECT id,created,updated,note,items FROM drafts WHERE id=?",new String[]{String.valueOf(id)})){
                if(c.moveToFirst())return new Draft(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4));
            }return null;
        }
        List<Draft> allDrafts(){
            ArrayList<Draft> a=new ArrayList<>();
            try(Cursor c=getReadableDatabase().rawQuery("SELECT id,created,updated,note,items FROM drafts ORDER BY id DESC",null)){
                while(c.moveToNext())a.add(new Draft(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4)));
            }return a;
        }
        int draftCount(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM drafts",null)){return c.moveToFirst()?c.getInt(0):0;}}
        void deleteDraft(long id){getWritableDatabase().delete("drafts","id=?",new String[]{String.valueOf(id)});}
    }
}
